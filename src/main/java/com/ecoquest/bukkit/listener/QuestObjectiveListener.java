package com.ecoquest.bukkit.listener;

import com.ecoquest.api.ObjectiveType;
import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.service.CraftAmountHelper;
import com.ecoquest.service.PlacedBlockTracker;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Tracks all 7 Survival quest objective events with anti-exploit guards.
 */
public final class QuestObjectiveListener implements Listener {
    private static final Set<Material> HARVEST_CROPS = EnumSet.of(
            Material.WHEAT,
            Material.CARROTS,
            Material.POTATOES,
            Material.BEETROOTS,
            Material.NETHER_WART,
            Material.COCOA,
            Material.SWEET_BERRY_BUSH,
            Material.TORCHFLOWER_CROP,
            Material.PITCHER_CROP
    );

    private final EcoQuestPlugin plugin;
    private final PlacedBlockTracker placedBlockTracker;
    private final NamespacedKey spawnerKey;

    public QuestObjectiveListener(EcoQuestPlugin plugin, PlacedBlockTracker placedBlockTracker) {
        this.plugin = plugin;
        this.placedBlockTracker = placedBlockTracker;
        this.spawnerKey = new NamespacedKey(plugin, "spawner_mob");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (plugin.ecoConfig().ignorePlacedBlocks() && !HARVEST_CROPS.contains(block.getType())) {
            placedBlockTracker.markPlaced(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        }
        plugin.handleObjectiveProgress(event.getPlayer(), ObjectiveType.PLACE_BLOCK, "", block.getType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        Material type = block.getType();

        if (HARVEST_CROPS.contains(type) && block.getBlockData() instanceof Ageable ageable) {
            if (plugin.ecoConfig().requireMatureCrops() && ageable.getAge() < ageable.getMaximumAge()) {
                return;
            }
            plugin.handleObjectiveProgress(player, ObjectiveType.HARVEST_CROP, "", type.name(), 1);
            return;
        }

        if (plugin.ecoConfig().ignorePlacedBlocks()
                && placedBlockTracker.consumeIfPlaced(block.getWorld().getName(), block.getX(), block.getY(), block.getZ())) {
            return;
        }

        plugin.handleObjectiveProgress(player, ObjectiveType.BREAK_BLOCK, "", type.name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!plugin.ecoConfig().ignoreSpawnerMobs()) {
            return;
        }
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER) {
            event.getEntity().getPersistentDataContainer().set(spawnerKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null) {
            return;
        }
        if (plugin.ecoConfig().ignoreSpawnerMobs()
                && entity.getPersistentDataContainer().has(spawnerKey, PersistentDataType.BYTE)) {
            return;
        }
        plugin.handleObjectiveProgress(killer, ObjectiveType.KILL_MOB, "", entity.getType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        String caughtKey = "FISH";
        int amount = 1;
        Entity caught = event.getCaught();
        if (caught instanceof Item itemEntity) {
            ItemStack stack = itemEntity.getItemStack();
            caughtKey = stack.getType().name();
            amount = Math.max(1, stack.getAmount());
        }
        plugin.handleObjectiveProgress(event.getPlayer(), ObjectiveType.FISH_ITEM, "", caughtKey, amount);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack result = event.getCurrentItem();
        if (result == null || result.getType().isAir()) {
            result = event.getRecipe().getResult();
        }
        if (result == null || result.getType().isAir()) {
            return;
        }

        List<Integer> ingredientAmounts = new ArrayList<>();
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (item != null && !item.getType().isAir()) {
                ingredientAmounts.add(item.getAmount());
            }
        }
        int[] matrixCounts = ingredientAmounts.stream().mapToInt(Integer::intValue).toArray();
        int space = availableSpaceFor(player.getInventory(), result);
        int crafted = CraftAmountHelper.computeCraftedAmount(result.getAmount(), matrixCounts, event.isShiftClick(), space);
        if (crafted > 0) {
            plugin.handleObjectiveProgress(player, ObjectiveType.CRAFT_ITEM, "", result.getType().name(), crafted);
        }
    }

    private int availableSpaceFor(Inventory inventory, ItemStack template) {
        int maxStack = template.getMaxStackSize();
        int space = 0;
        for (ItemStack slot : inventory.getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                space += maxStack;
            } else if (slot.isSimilar(template) && slot.getAmount() < maxStack) {
                space += (maxStack - slot.getAmount());
            }
        }
        return space;
    }
}
