package com.mcquest.service;

import com.mcquest.model.ComputedReward;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardItemSpec;
import com.mcquest.model.RewardLedgerEntry;
import com.mcquest.storage.QuestRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Atomic 2-phase reward claim service preventing double-claims and unsafe post-crash console retries.
 */
public final class RewardClaimService {
    private static final Pattern SAFE_PLAYER_NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Pattern SAFE_QUEST_ID = Pattern.compile("^[A-Za-z0-9_\\-]{1,64}$");

    private final QuestRepository repository;
    private final Set<Long> inFlightQuestRows = ConcurrentHashMap.newKeySet();

    public RewardClaimService(QuestRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public static boolean isSafePlayerName(String name) {
        return name != null && SAFE_PLAYER_NAME.matcher(name).matches();
    }

    public static String sanitizeCommand(String template, String playerName, String questId) {
        if (!isSafePlayerName(playerName)) {
            throw new IllegalArgumentException("Unsafe player name for console command: " + playerName);
        }
        String safeQuestId = (questId != null && SAFE_QUEST_ID.matcher(questId).matches())
                ? questId
                : "quest";
        return template
                .replace("%player%", playerName)
                .replace("<player>", playerName)
                .replace("%quest%", safeQuestId)
                .replace("<quest>", safeQuestId);
    }

    public ClaimResult claim(
            PlayerSession session,
            PlayerQuest quest,
            QuestDefinition definition,
            String playerName,
            ComputedReward reward,
            RewardDeliveryExecutor deliveryExecutor,
            PreClaimValidator preClaimValidator,
            Instant now
    ) {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(reward, "reward");
        Objects.requireNonNull(deliveryExecutor, "deliveryExecutor");

        if (!reward.commands().isEmpty() && !isSafePlayerName(playerName)) {
            return new ClaimResult(ClaimOutcomeStatus.UNSAFE_PLAYER_NAME, null, reward, "Unsafe player name: " + playerName);
        }

        if (quest.status() == QuestStatus.CLAIMING) {
            return new ClaimResult(ClaimOutcomeStatus.STUCK_CLAIMING, quest.claimToken(), reward, "Pending admin reconciliation");
        }
        if (quest.status() != QuestStatus.COMPLETED) {
            return new ClaimResult(ClaimOutcomeStatus.NOT_CLAIMABLE, quest.claimToken(), reward, "Quest status is " + quest.status());
        }

        if (!inFlightQuestRows.add(quest.id())) {
            return new ClaimResult(ClaimOutcomeStatus.IN_FLIGHT, null, reward, "Claim already in progress");
        }

        try {
            if (preClaimValidator != null) {
                String validationError = preClaimValidator.validate(reward);
                if (validationError != null) {
                    return new ClaimResult(ClaimOutcomeStatus.PRECHECK_FAILED, null, reward, validationError);
                }
            }

            String claimToken = UUID.randomUUID().toString();
            String itemsSummary = reward.items().stream()
                    .map(RewardItemSpec::material)
                    .collect(Collectors.joining(","));
            String commandsSummary = String.join(" | ", reward.commands());

            QuestRepository.ClaimStartOutcome start = repository.tryBeginClaim(
                    quest.id(),
                    quest.playerUuid(),
                    playerName,
                    claimToken,
                    reward.moneyAmount(),
                    itemsSummary,
                    commandsSummary,
                    now
            );

            if (start.status() == QuestRepository.ClaimStartStatus.STUCK_CLAIMING) {
                return new ClaimResult(ClaimOutcomeStatus.STUCK_CLAIMING, start.existingClaimToken(), reward, "Stuck in CLAIMING");
            }
            if (start.status() != QuestRepository.ClaimStartStatus.STARTED) {
                return new ClaimResult(ClaimOutcomeStatus.NOT_CLAIMABLE, start.existingClaimToken(), reward, "Already claimed or in progress");
            }

            if (session != null) {
                session.updateQuest(quest.withStatus(QuestStatus.CLAIMING, claimToken, null));
            }

            try {
                deliveryExecutor.deliver(definition, quest, reward);
            } catch (Exception ex) {
                repository.recordClaimFailure(claimToken, ex.getMessage(), now);
                return new ClaimResult(ClaimOutcomeStatus.DELIVERY_FAILED, claimToken, reward, ex.getMessage());
            }

            repository.completeClaimSuccess(quest.id(), claimToken, quest.playerUuid(), quest.cycleKey(), now);
            if (session != null) {
                session.updateQuest(quest.withStatus(QuestStatus.CLAIMED, claimToken, now));
                session.incrementClaimsCount(quest.cycleType());
            }
            return new ClaimResult(ClaimOutcomeStatus.SUCCESS, claimToken, reward, null);
        } finally {
            inFlightQuestRows.remove(quest.id());
        }
    }

    /**
     * Executes the 2-phase claim flow asynchronously:
     * pre-checks on caller thread -> phase 1 DB tryBeginClaim on dbExecutor ->
     * phase 2 reward delivery on mainThreadExecutor -> phase 3 DB finalize on dbExecutor.
     */
    public CompletableFuture<ClaimResult> claimAsync(
            PlayerSession session,
            PlayerQuest quest,
            QuestDefinition definition,
            String playerName,
            ComputedReward reward,
            RewardDeliveryExecutor deliveryExecutor,
            PreClaimValidator preClaimValidator,
            BooleanSupplier canDeliverOnMainThread,
            Executor dbExecutor,
            Executor mainThreadExecutor,
            Instant now
    ) {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(reward, "reward");
        Objects.requireNonNull(deliveryExecutor, "deliveryExecutor");
        Objects.requireNonNull(dbExecutor, "dbExecutor");
        Objects.requireNonNull(mainThreadExecutor, "mainThreadExecutor");

        if (!reward.commands().isEmpty() && !isSafePlayerName(playerName)) {
            return CompletableFuture.completedFuture(new ClaimResult(
                    ClaimOutcomeStatus.UNSAFE_PLAYER_NAME, null, reward, "Unsafe player name: " + playerName
            ));
        }

        if (quest.status() == QuestStatus.CLAIMING) {
            return CompletableFuture.completedFuture(new ClaimResult(
                    ClaimOutcomeStatus.STUCK_CLAIMING, quest.claimToken(), reward, "Pending admin reconciliation"
            ));
        }
        if (quest.status() != QuestStatus.COMPLETED) {
            return CompletableFuture.completedFuture(new ClaimResult(
                    ClaimOutcomeStatus.NOT_CLAIMABLE, quest.claimToken(), reward, "Quest status is " + quest.status()
            ));
        }

        if (!inFlightQuestRows.add(quest.id())) {
            return CompletableFuture.completedFuture(new ClaimResult(
                    ClaimOutcomeStatus.IN_FLIGHT, null, reward, "Claim already in progress"
            ));
        }

        try {
            if (preClaimValidator != null) {
                String validationError = preClaimValidator.validate(reward);
                if (validationError != null) {
                    inFlightQuestRows.remove(quest.id());
                    return CompletableFuture.completedFuture(new ClaimResult(
                            ClaimOutcomeStatus.PRECHECK_FAILED, null, reward, validationError
                    ));
                }
            }
        } catch (Throwable ex) {
            inFlightQuestRows.remove(quest.id());
            return CompletableFuture.failedFuture(ex);
        }

        String claimToken = UUID.randomUUID().toString();
        String itemsSummary = reward.items().stream()
                .map(RewardItemSpec::material)
                .collect(Collectors.joining(","));
        String commandsSummary = String.join(" | ", reward.commands());

        return CompletableFuture.supplyAsync(() -> {
            QuestRepository.ClaimStartOutcome start = repository.tryBeginClaim(
                    quest.id(),
                    quest.playerUuid(),
                    playerName,
                    claimToken,
                    reward.moneyAmount(),
                    itemsSummary,
                    commandsSummary,
                    now
            );
            if (start.status() == QuestRepository.ClaimStartStatus.STUCK_CLAIMING) {
                return new ClaimResult(ClaimOutcomeStatus.STUCK_CLAIMING, start.existingClaimToken(), reward, "Stuck in CLAIMING");
            }
            if (start.status() != QuestRepository.ClaimStartStatus.STARTED) {
                return new ClaimResult(ClaimOutcomeStatus.NOT_CLAIMABLE, start.existingClaimToken(), reward, "Already claimed or in progress");
            }
            if (session != null) {
                session.updateQuest(quest.withStatus(QuestStatus.CLAIMING, claimToken, null));
            }
            return null;
        }, dbExecutor).thenCompose(earlyResult -> {
            if (earlyResult != null) {
                return CompletableFuture.completedFuture(earlyResult);
            }
            return CompletableFuture.supplyAsync(() -> {
                if (canDeliverOnMainThread != null && !canDeliverOnMainThread.getAsBoolean()) {
                    return new DeliveryStepOutcome(true, false, "Player disconnected before reward delivery");
                }
                try {
                    deliveryExecutor.deliver(definition, quest, reward);
                    return new DeliveryStepOutcome(false, true, null);
                } catch (Throwable ex) {
                    return new DeliveryStepOutcome(false, false, ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
                }
            }, mainThreadExecutor).thenApplyAsync(delivery -> {
                if (delivery.abortedBeforeDelivery()) {
                    repository.reconcileRetry(claimToken, now);
                    if (session != null) {
                        session.updateQuest(quest.withStatus(QuestStatus.COMPLETED, null, null));
                    }
                    return new ClaimResult(ClaimOutcomeStatus.NOT_CLAIMABLE, claimToken, reward, delivery.errorMessage());
                }
                if (!delivery.delivered()) {
                    repository.recordClaimFailure(claimToken, delivery.errorMessage(), now);
                    return new ClaimResult(ClaimOutcomeStatus.DELIVERY_FAILED, claimToken, reward, delivery.errorMessage());
                }
                repository.completeClaimSuccess(quest.id(), claimToken, quest.playerUuid(), quest.cycleKey(), now);
                if (session != null) {
                    session.updateQuest(quest.withStatus(QuestStatus.CLAIMED, claimToken, now));
                    session.incrementClaimsCount(quest.cycleType());
                }
                return new ClaimResult(ClaimOutcomeStatus.SUCCESS, claimToken, reward, null);
            }, dbExecutor);
        }).whenComplete((res, ex) -> inFlightQuestRows.remove(quest.id()));
    }

    private record DeliveryStepOutcome(boolean abortedBeforeDelivery, boolean delivered, String errorMessage) {
    }

    public List<RewardLedgerEntry> listPendingReconciliations() {
        return repository.listPendingClaims();
    }

    public boolean reconcileMarkDelivered(String claimToken, Instant now) {
        return repository.reconcileMarkDelivered(claimToken, now);
    }

    public boolean reconcileRetry(String claimToken, Instant now) {
        return repository.reconcileRetry(claimToken, now);
    }

    @FunctionalInterface
    public interface PreClaimValidator {
        /**
         * @return null if valid, or a non-null error key/message when claim should be refused before CLAIMING.
         */
        String validate(ComputedReward reward);
    }

    @FunctionalInterface
    public interface RewardDeliveryExecutor {
        void deliver(QuestDefinition definition, PlayerQuest quest, ComputedReward reward) throws Exception;
    }

    public enum ClaimOutcomeStatus {
        SUCCESS,
        NOT_CLAIMABLE,
        IN_FLIGHT,
        STUCK_CLAIMING,
        PRECHECK_FAILED,
        UNSAFE_PLAYER_NAME,
        DELIVERY_FAILED
    }

    public record ClaimResult(
            ClaimOutcomeStatus status,
            String claimToken,
            ComputedReward reward,
            String detail
    ) {
    }
}
