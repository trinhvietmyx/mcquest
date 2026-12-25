package com.mcquest.bukkit.listener;

import com.mcquest.api.ObjectiveType;
import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.service.AfkActivityTracker;
import com.mcquest.service.CraftAmountHelper;
import com.mcquest.service.PlacedBlockTracker;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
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

    private final McQuestPlugin plugin;
    private final PlacedBlockTracker placedBlockTracker;
    private final AfkActivityTracker afkTracker;
    private final NamespacedKey spawnerKey;

    public QuestObjectiveListener(McQuestPlugin plugin, PlacedBlockTracker placedBlockTracker) {
        this(plugin, placedBlockTracker, plugin.afkTracker());
    }

    public QuestObjectiveListener(McQuestPlugin plugin, PlacedBlockTracker placedBlockTracker, AfkActivityTracker afkTracker) {
        this.plugin = plugin;
        this.placedBlockTracker = placedBlockTracker;
        this.afkTracker = afkTracker;
        this.spawnerKey = new NamespacedKey(plugin, "spawner_mob");
    }

    public static boolean isIgnoredSpawnReason(CreatureSpawnEvent.SpawnReason reason) {
        return reason == CreatureSpawnEvent.SpawnReason.SPAWNER
                || reason == CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER
                || reason == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG;
    }

    private boolean isIgnoredGameMode(Player player) {
        if (!plugin.ecoConfig().ignoreCreativeMode()) {
            return false;
        }
        GameMode mode = player.getGameMode();
        return mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR;
    }

    private void markActive(Player player) {
        if (afkTracker != null && player != null) {
            afkTracker.recordActivity(player.getUniqueId(), Instant.now());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        Player player = event.getPlayer();
        markActive(player);
        // Always mark placed blocks (even in Creative) to prevent place-in-Creative -> mine-in-Survival exploits.
        if (plugin.ecoConfig().ignorePlacedBlocks() && !HARVEST_CROPS.contains(block.getType())) {
            placedBlockTracker.markPlaced(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        }
        if (isIgnoredGameMode(player)) {
            return;
        }
        plugin.handleObjectiveProgress(player, ObjectiveType.PLACE_BLOCK, "", block.getType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        Material type = block.getType();
        markActive(player);

        if (HARVEST_CROPS.contains(type) && block.getBlockData() instanceof Ageable ageable) {
            if (isIgnoredGameMode(player)) {
                return;
            }
            if (plugin.ecoConfig().requireMatureCrops() && ageable.getAge() < ageable.getMaximumAge()) {
                return;
            }
            plugin.handleObjectiveProgress(player, ObjectiveType.HARVEST_CROP, "", type.name(), 1);
            return;
        }

        boolean wasPlaced = plugin.ecoConfig().ignorePlacedBlocks()
                && placedBlockTracker.consumeIfPlaced(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        if (wasPlaced || isIgnoredGameMode(player)) {
            return;
        }

        plugin.handleObjectiveProgress(player, ObjectiveType.BREAK_BLOCK, "", type.name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        handlePistonMove(event.getBlock().getWorld().getName(), event.getBlocks(), event.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        handlePistonMove(event.getBlock().getWorld().getName(), event.getBlocks(), event.getDirection());
    }

    private void handlePistonMove(String worldName, List<Block> blocks, BlockFace direction) {
        if (!plugin.ecoConfig().ignorePlacedBlocks() || !plugin.ecoConfig().trackPistonMoves() || blocks.isEmpty()) {
            return;
        }
        List<PlacedBlockTracker.BlockPosKey> moved = new ArrayList<>(blocks.size());
        for (Block b : blocks) {
            moved.add(new PlacedBlockTracker.BlockPosKey(worldName, b.getX(), b.getY(), b.getZ()));
        }
        placedBlockTracker.shiftMovedBlocks(worldName, moved, direction.getModX(), direction.getModY(), direction.getModZ());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!plugin.ecoConfig().ignoreSpawnerMobs()) {
            return;
        }
        if (isIgnoredSpawnReason(event.getSpawnReason())) {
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
        markActive(killer);
        if (isIgnoredGameMode(killer)) {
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
        Player player = event.getPlayer();
        markActive(player);
        if (isIgnoredGameMode(player)) {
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
        plugin.handleObjectiveProgress(player, ObjectiveType.FISH_ITEM, "", caughtKey, amount);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getAction() == InventoryAction.NOTHING) {
            return;
        }
        markActive(player);
        if (isIgnoredGameMode(player)) {
            return;
        }
        ItemStack result = event.getCurrentItem();
        if (result == null || result.getType().isAir()) {
            result = event.getRecipe().getResult();
        }
        if (result == null || result.getType().isAir()) {
            return;
        }
        if (!event.isShiftClick() && event.getAction().name().startsWith("PICKUP_")) {
            ItemStack cursor = event.getCursor();
            if (cursor != null && !cursor.getType().isAir()) {
                if (!cursor.isSimilar(result) || cursor.getAmount() + result.getAmount() > cursor.getMaxStackSize()) {
                    return;
                }
            }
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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFurnaceExtract(FurnaceExtractEvent event) {
        Player player = event.getPlayer();
        markActive(player);
        if (isIgnoredGameMode(player)) {
            return;
        }
        int amount = event.getItemAmount();
        if (amount > 0 && event.getItemType() != null && !event.getItemType().isAir()) {
            plugin.handleObjectiveProgress(player, ObjectiveType.SMELT_ITEM, "", event.getItemType().name(), amount);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityBreed(EntityBreedEvent event) {
        if (!(event.getBreeder() instanceof Player player)) {
            return;
        }
        markActive(player);
        if (isIgnoredGameMode(player)) {
            return;
        }
        plugin.handleObjectiveProgress(player, ObjectiveType.BREED_MOB, "", event.getEntityType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityTame(EntityTameEvent event) {
        if (!(event.getOwner() instanceof Player player)) {
            return;
        }
        markActive(player);
        if (isIgnoredGameMode(player)) {
            return;
        }
        plugin.handleObjectiveProgress(player, ObjectiveType.TAME_MOB, "", event.getEntityType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        markActive(player);
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        if (isIgnoredGameMode(player)) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.SWEET_BERRY_BUSH) {
            return;
        }
        if (!(block.getBlockData() instanceof Ageable ageable)) {
            return;
        }
        int age = ageable.getAge();
        int maxAge = ageable.getMaximumAge();
        ItemStack inHand = event.getItem();
        if (inHand != null && inHand.getType() == Material.BONE_MEAL && age < maxAge) {
            return;
        }
        int minHarvestAge = plugin.ecoConfig().requireMatureCrops() ? maxAge : 2;
        if (age >= minHarvestAge) {
            plugin.handleObjectiveProgress(player, ObjectiveType.HARVEST_CROP, "", Material.SWEET_BERRY_BUSH.name(), 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (afkTracker == null) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (from.getWorld() == to.getWorld()
                && from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()
                && AfkActivityTracker.angularDelta(to.getYaw(), from.getYaw()) < 5.0f
                && AfkActivityTracker.angularDelta(to.getPitch(), from.getPitch()) < 5.0f) {
            return;
        }
        afkTracker.recordMovement(
                event.getPlayer().getUniqueId(),
                to.getWorld() != null ? to.getWorld().getName() : "",
                to.getBlockX(),
                to.getBlockY(),
                to.getBlockZ(),
                to.getYaw(),
                to.getPitch(),
                Instant.now()
        );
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
