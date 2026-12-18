package com.mcquest.bukkit.reward;

import com.mcquest.api.RewardProvider;
import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.bukkit.hook.EconomyBridge;
import com.mcquest.model.ComputedReward;
import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.RewardItemSpec;
import com.mcquest.service.RewardClaimService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Executes reward delivery on the Paper main thread (Vault money, items, sanitized commands, custom providers).
 */
public final class BukkitRewardExecutor {
    private final McQuestPlugin plugin;
    private final EconomyBridge economyBridge;

    public BukkitRewardExecutor(McQuestPlugin plugin, EconomyBridge economyBridge) {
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
                ItemStack stack = buildItemStack(itemSpec, mat, batch);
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

    private ItemStack buildItemStack(RewardItemSpec spec, Material mat, int amount) {
        ItemStack stack = new ItemStack(mat, amount);
        if (!spec.hasCustomMeta()) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (spec.displayName() != null) {
            meta.displayName(plugin.messageService().parseRich("<!italic>" + spec.displayName()));
        }
        if (!spec.lore().isEmpty()) {
            List<Component> lore = new ArrayList<>(spec.lore().size());
            for (String line : spec.lore()) {
                lore.add(plugin.messageService().parseRich("<!italic>" + line));
            }
            meta.lore(lore);
        }
        for (Map.Entry<String, Integer> entry : spec.enchantments().entrySet()) {
            Enchantment ench = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(entry.getKey()));
            if (ench != null) {
                meta.addEnchant(ench, entry.getValue(), true);
            }
        }
        if (spec.customModelData() != null) {
            meta.setCustomModelData(spec.customModelData());
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public String describeReward(ComputedReward reward) {
        List<String> parts = new ArrayList<>();
        if (reward.moneyAmount() > 0) {
            parts.add(economyBridge.formatMoney(reward.moneyAmount()));
        }
        for (RewardItemSpec item : reward.items()) {
            String label = item.displayName() != null
                    ? PlainTextComponentSerializer.plainText().serialize(plugin.messageService().parseRich(item.displayName()))
                    : item.material();
            parts.add(item.amount() + "x " + label);
        }
        if (parts.isEmpty() && !reward.commands().isEmpty()) {
            boolean en = "en".equalsIgnoreCase(plugin.ecoConfig().language());
            parts.add(reward.commands().size() + (en ? " special reward(s)" : " phần thưởng đặc biệt"));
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
