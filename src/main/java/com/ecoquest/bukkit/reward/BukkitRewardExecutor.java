package com.ecoquest.bukkit.reward;

import com.ecoquest.api.RewardProvider;
import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.bukkit.hook.EconomyBridge;
import com.ecoquest.model.ComputedReward;
import com.ecoquest.model.FullInventoryPolicy;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestDefinition;
import com.ecoquest.model.RewardItemSpec;
import com.ecoquest.service.RewardClaimService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Executes reward delivery on the Paper main thread (Vault money, items, sanitized commands, custom providers).
 */
public final class BukkitRewardExecutor {
    private final EcoQuestPlugin plugin;
    private final EconomyBridge economyBridge;

    public BukkitRewardExecutor(EcoQuestPlugin plugin, EconomyBridge economyBridge) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.economyBridge = Objects.requireNonNull(economyBridge, "economyBridge");
    }

    /**
     * Checks whether the player has enough free inventory slots when FullInventoryPolicy is REQUIRE_SPACE.
     *
     * @return null if OK, or required slots string error when insufficient space
     */
    public String checkInventorySpaceIfRequired(Player player, ComputedReward reward) {
        if (plugin.ecoConfig().fullInventoryPolicy() != FullInventoryPolicy.REQUIRE_SPACE) {
            return null;
        }
        if (reward.items().isEmpty()) {
            return null;
        }
        int requiredSlots = countRequiredSlots(player.getInventory(), reward.items());
        if (requiredSlots > 0) {
            return String.valueOf(requiredSlots);
        }
        return null;
    }

    public void deliverOnMainThread(Player player, QuestDefinition definition, PlayerQuest quest, ComputedReward reward) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Reward delivery must execute on the main server thread");
        }

        if (reward.moneyAmount() > 0 && economyBridge.isAvailable()) {
            boolean ok = economyBridge.deposit(player.getUniqueId(), player.getName(), reward.moneyAmount());
            if (!ok) {
                throw new IllegalStateException("Vault economy deposit failed for " + player.getName());
            }
        }

        boolean droppedAny = false;
        for (RewardItemSpec itemSpec : reward.items()) {
            Material mat = Material.matchMaterial(itemSpec.material());
            if (mat == null || !mat.isItem()) {
                continue;
            }
            int remaining = itemSpec.amount();
            int maxStack = mat.getMaxStackSize();
            while (remaining > 0) {
                int batch = Math.min(remaining, maxStack);
                remaining -= batch;
                ItemStack stack = new ItemStack(mat, batch);
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
                if (!overflow.isEmpty()) {
                    droppedAny = true;
                    for (ItemStack extra : overflow.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), extra);
                    }
                }
            }
        }

        if (droppedAny) {
            player.sendMessage(plugin.messageService().format("quest-claim-dropped-items", Map.of()));
        }

        for (String cmdTemplate : reward.commands()) {
            if (cmdTemplate == null || cmdTemplate.isBlank()) {
                continue;
            }
            String sanitized = RewardClaimService.sanitizeCommand(cmdTemplate, player.getName(), quest.questId());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), sanitized);
        }

        for (RewardProvider provider : plugin.api().getRewardProviders()) {
            provider.grant(player, definition, quest, reward);
        }
    }

    public String describeReward(ComputedReward reward) {
        List<String> parts = new ArrayList<>();
        if (reward.moneyAmount() > 0) {
            parts.add(economyBridge.formatMoney(reward.moneyAmount()));
        }
        for (RewardItemSpec item : reward.items()) {
            parts.add(item.amount() + "x " + item.material());
        }
        if (parts.isEmpty() && !reward.commands().isEmpty()) {
            parts.add(reward.commands().size() + " phần thưởng đặc biệt");
        }
        return String.join(", ", parts);
    }

    private int countRequiredSlots(PlayerInventory inventory, List<RewardItemSpec> items) {
        int freeSlots = 0;
        for (ItemStack slot : inventory.getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                freeSlots++;
            }
        }
        int neededSlots = 0;
        for (RewardItemSpec spec : items) {
            Material mat = Material.matchMaterial(spec.material());
            int maxStack = mat != null ? Math.max(1, mat.getMaxStackSize()) : 64;
            neededSlots += (int) Math.ceil(spec.amount() / (double) maxStack);
        }
        return Math.max(0, neededSlots - freeSlots);
    }
}
