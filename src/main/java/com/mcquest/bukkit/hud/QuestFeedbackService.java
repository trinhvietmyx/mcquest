package com.mcquest.bukkit.hud;

import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.config.McQuestConfig;
import com.mcquest.model.PlayerPreferences;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Provides polished in-game feedback: auto-hiding progress BossBar, completion Title, UI sounds,
 * short progress cooldown throttling, and per-player toggle preferences.
 */
public final class QuestFeedbackService {
    private final McQuestPlugin plugin;
    private final Map<UUID, ActiveBossBar> activeBars = new ConcurrentHashMap<>();
    private final Set<UUID> mutedSounds = ConcurrentHashMap.newKeySet();
    private final Set<UUID> mutedBossbars = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastProgressFeedbackMs = new ConcurrentHashMap<>();

    public QuestFeedbackService(McQuestPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Toggles sound feedback for a player.
     *
     * @return true if sound is now enabled, false if muted
     */
    public boolean toggleSound(UUID uuid) {
        if (mutedSounds.contains(uuid)) {
            mutedSounds.remove(uuid);
            return true;
        }
        mutedSounds.add(uuid);
        return false;
    }

    /**
     * Toggles progress BossBar feedback for a player.
     *
     * @return true if BossBar is now enabled, false if hidden
     */
    public boolean toggleBossbar(UUID uuid) {
        if (mutedBossbars.contains(uuid)) {
            mutedBossbars.remove(uuid);
            return true;
        }
        mutedBossbars.add(uuid);
        clearPlayer(uuid);
        return false;
    }

    /**
     * Applies loaded persistent preferences into memory for an online player.
     */
    public void applyPreferences(PlayerPreferences preferences) {
        if (preferences == null) {
            return;
        }
        UUID uuid = preferences.playerUuid();
        if (preferences.soundEnabled()) {
            mutedSounds.remove(uuid);
        } else {
            mutedSounds.add(uuid);
        }
        if (preferences.bossbarEnabled()) {
            mutedBossbars.remove(uuid);
        } else {
            mutedBossbars.add(uuid);
            clearPlayer(uuid);
        }
    }

    public PlayerPreferences snapshotPreferences(UUID uuid) {
        return new PlayerPreferences(uuid, isSoundEnabledFor(uuid), isBossbarEnabledFor(uuid), Instant.now());
    }

    public boolean isSoundEnabledFor(UUID uuid) {
        return uuid != null && !mutedSounds.contains(uuid);
    }

    public boolean isBossbarEnabledFor(UUID uuid) {
        return uuid != null && !mutedBossbars.contains(uuid);
    }

    public boolean shouldEmitProgressFeedback(UUID uuid, long nowMillis, int cooldownMs, boolean completedNow) {
        if (uuid == null) {
            return false;
        }
        if (completedNow || cooldownMs <= 0) {
            lastProgressFeedbackMs.put(uuid, nowMillis);
            return true;
        }
        Long last = lastProgressFeedbackMs.get(uuid);
        if (last != null && (nowMillis - last) < cooldownMs) {
            return false;
        }
        lastProgressFeedbackMs.put(uuid, nowMillis);
        return true;
    }

    public void playClick(Player player) {
        playSound(player, Sound.UI_BUTTON_CLICK, 0.7f, 1.15f);
    }

    public void playTabSwitch(Player player) {
        playSound(player, Sound.ITEM_BOOK_PAGE_TURN, 0.9f, 1.1f);
    }

    public void playClose(Player player) {
        playSound(player, Sound.BLOCK_CHEST_CLOSE, 0.6f, 1.25f);
    }

    public void playDeny(Player player) {
        playSound(player, Sound.ENTITY_VILLAGER_NO, 0.8f, 0.95f);
    }

    public void playReroll(Player player) {
        playSound(player, Sound.ENTITY_ENDER_EYE_LAUNCH, 0.7f, 1.3f);
    }

    public void playClaim(Player player) {
        playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.75f, 1.45f);
        playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.85f, 1.2f);
    }

    public void onProgress(Player player, String questName, int progress, int target, boolean completedNow) {
        if (player == null || !player.isOnline()) {
            return;
        }
        UUID uuid = player.getUniqueId();
        McQuestConfig config = plugin.ecoConfig();
        boolean en = "en".equalsIgnoreCase(config.language());

        if (!shouldEmitProgressFeedback(uuid, System.currentTimeMillis(), config.progressFeedbackCooldownMs(), completedNow)) {
            return;
        }

        if (completedNow) {
            playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.1f);
            if (config.titleOnComplete()) {
                Component title = plugin.messageService().parseRich(en
                        ? "<gradient:#10b981:#f59e0b><bold>✦ COMPLETED ✦</bold></gradient>"
                        : "<gradient:#10b981:#f59e0b><bold>✦ HOÀN THÀNH ✦</bold></gradient>");
                Component subtitle = plugin.messageService().parseRich(en
                        ? "<yellow><quest></yellow> <dark_gray>·</dark_gray> <gray>Run <green>/quest</green> to claim</gray>"
                        : "<yellow><quest></yellow> <dark_gray>·</dark_gray> <gray>Gõ <green>/quest</green> nhận thưởng</gray>",
                        Map.of("quest", questName));
                player.showTitle(Title.title(
                        title,
                        subtitle,
                        Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2600), Duration.ofMillis(450))
                ));
            }
        } else {
            playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.35f);
        }

        if (config.bossbarEnabled() && isBossbarEnabledFor(uuid) && target > 0) {
            showProgressBossBar(player, questName, progress, target, completedNow, config.bossbarDurationSeconds(), en);
        }
    }

    private void showProgressBossBar(
            Player player,
            String questName,
            int progress,
            int target,
            boolean completedNow,
            int durationSeconds,
            boolean en
    ) {
        UUID uuid = player.getUniqueId();
        float fraction = Math.max(0f, Math.min(1f, progress / (float) target));
        int pct = Math.round(fraction * 100f);

        BossBar.Color color = completedNow
                ? BossBar.Color.GREEN
                : (fraction >= 0.5f ? BossBar.Color.YELLOW : BossBar.Color.BLUE);

        String label = completedNow
                ? (en
                        ? "<green><bold>✔ <quest></bold></green> <dark_gray>·</dark_gray> <gold>Ready to claim!</gold>"
                        : "<green><bold>✔ <quest></bold></green> <dark_gray>·</dark_gray> <gold>Sẵn sàng nhận thưởng!</gold>")
                : "<gradient:#34d399:#fbbf24><quest></gradient> <dark_gray>┃</dark_gray> <white>" + progress + "/" + target + "</white> <gray>(" + pct + "%)</gray>";
        Component name = plugin.messageService().parseRich(label, Map.of("quest", questName));

        ActiveBossBar existing = activeBars.get(uuid);
        if (existing != null) {
            if (existing.hideTask != null) {
                existing.hideTask.cancel();
            }
            existing.bar.name(name);
            existing.bar.progress(fraction);
            existing.bar.color(color);
            BukkitTask hideTask = scheduleHide(uuid, durationSeconds);
            activeBars.put(uuid, new ActiveBossBar(existing.bar, hideTask));
            return;
        }

        BossBar bar = BossBar.bossBar(name, fraction, color, BossBar.Overlay.NOTCHED_10);
        player.showBossBar(bar);
        BukkitTask hideTask = scheduleHide(uuid, durationSeconds);
        activeBars.put(uuid, new ActiveBossBar(bar, hideTask));
    }

    private BukkitTask scheduleHide(UUID uuid, int durationSeconds) {
        long delayTicks = Math.max(1, durationSeconds) * 20L;
        return Bukkit.getScheduler().runTaskLater(plugin, () -> clearPlayer(uuid), delayTicks);
    }

    public void clearPlayer(UUID uuid) {
        ActiveBossBar active = activeBars.remove(uuid);
        if (active == null) {
            return;
        }
        if (active.hideTask != null) {
            active.hideTask.cancel();
        }
        Player online = Bukkit.getServer() != null ? Bukkit.getPlayer(uuid) : null;
        if (online != null) {
            online.hideBossBar(active.bar);
        }
    }

    public void onPlayerQuit(UUID uuid) {
        clearPlayer(uuid);
        if (uuid != null) {
            mutedSounds.remove(uuid);
            mutedBossbars.remove(uuid);
            lastProgressFeedbackMs.remove(uuid);
        }
    }

    public void clearAll() {
        for (UUID uuid : activeBars.keySet().toArray(UUID[]::new)) {
            clearPlayer(uuid);
        }
        mutedSounds.clear();
        mutedBossbars.clear();
        lastProgressFeedbackMs.clear();
    }

    private void playSound(Player player, Sound sound, float volume, float pitch) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!plugin.ecoConfig().soundsEnabled() || !isSoundEnabledFor(player.getUniqueId())) {
            return;
        }
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    private record ActiveBossBar(BossBar bar, BukkitTask hideTask) {
    }
}
