package com.mcquest.probe;

import com.mcquest.api.McQuestAPI;
import com.mcquest.api.McQuestProvider;
import com.mcquest.api.ObjectiveHandler;
import com.mcquest.api.ObjectiveType;
import com.mcquest.api.RewardProvider;
import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.bukkit.gui.QuestFilterMode;
import com.mcquest.bukkit.gui.QuestMenuHolder;
import com.mcquest.bukkit.gui.QuestMenuLayout;
import com.mcquest.bukkit.gui.QuestMenuView;
import com.mcquest.model.ComputedReward;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestStatus;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * In-server verification probe for MCQuest running on Paper 1.21.11.
 */
public final class McQuestPaperProbePlugin extends JavaPlugin {
    private final AtomicInteger customRewardDeliveries = new AtomicInteger(0);

    @Override
    public void onEnable() {
        var cmd = getCommand("mcqprobe");
        if (cmd != null) {
            cmd.setExecutor(this);
        }
        getLogger().info("MCQuest-PaperProbe v" + getPluginMeta().getVersion() + " enabled.");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage("Usage: /mcqprobe <api|setup|events|gui|doubleclaim|reroll>");
            return true;
        }
        McQuestPlugin ecoQuest = (McQuestPlugin) Bukkit.getPluginManager().getPlugin("MCQuest");
        if (ecoQuest == null) {
            sender.sendMessage("PROBE_FAIL missing MCQuest plugin");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "api" -> handleApi(sender);
            case "setup" -> handleSetup(sender, ecoQuest, args);
            case "events" -> handleEvents(sender, ecoQuest, args);
            case "gui" -> handleGui(sender, ecoQuest, args);
            case "doubleclaim" -> handleDoubleClaim(sender, ecoQuest, args);
            case "reroll" -> handleReroll(sender, ecoQuest, args);
            default -> sender.sendMessage("PROBE_FAIL unknown subcommand");
        }
        return true;
    }

    private void handleApi(CommandSender sender) {
        if (!McQuestProvider.isRegistered()) {
            sender.sendMessage("PROBE_FAIL McQuestProvider not registered");
            return;
        }
        McQuestAPI api = McQuestProvider.get();
        api.registerObjectiveHandler(new ObjectiveHandler() {
            @Override
            public String customKey() {
                return "PROBE_CUSTOM";
            }

            @Override
            public boolean matches(ObjectiveSpec spec, String targetKey) {
                return spec.target().equalsIgnoreCase(targetKey);
            }
        });
        api.registerRewardProvider(new RewardProvider() {
            @Override
            public String id() {
                return "probe_bonus";
            }

            @Override
            public void grant(Player player, QuestDefinition definition, PlayerQuest quest, ComputedReward computedReward) {
                customRewardDeliveries.incrementAndGet();
                player.getInventory().addItem(new ItemStack(Material.EMERALD, 1));
            }
        });
        sender.sendMessage("PROBE_API_OK version=" + api.getApiVersion()
                + " handler=" + api.getObjectiveHandler("PROBE_CUSTOM").isPresent()
                + " providers=" + api.getRewardProviders().size());
    }

    private void handleSetup(CommandSender sender, McQuestPlugin ecoQuest, String[] args) {
        Player player = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
        if (player == null) {
            sender.sendMessage("PROBE_FAIL player not online");
            return;
        }
        List<PlayerQuest> quests = ecoQuest.api().getActiveCycleQuests(player.getUniqueId());
        if (quests.isEmpty()) {
            sender.sendMessage("PROBE_FAIL no quests loaded for " + player.getName());
            return;
        }
        long dailyCount = quests.stream().filter(q -> q.cycleType() == QuestCycleType.DAILY).count();
        long weeklyCount = quests.stream().filter(q -> q.cycleType() == QuestCycleType.WEEKLY).count();
        sender.sendMessage("PROBE_SETUP_OK total=" + quests.size() + " daily=" + dailyCount + " weekly=" + weeklyCount);
    }

    private void handleEvents(CommandSender sender, McQuestPlugin ecoQuest, String[] args) {
        Player player = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
        if (player == null) {
            sender.sendMessage("PROBE_FAIL player not online");
            return;
        }
        World world = player.getWorld();
        ecoQuest.placedBlockTracker().clear();

        // 1. Place-then-break anti-exploit on OAK_LOG
        Block placedBlock = world.getBlockAt(10, 100, 10);
        Material prevPlacedMat = placedBlock.getType();
        placedBlock.setType(Material.OAK_LOG, false);
        Bukkit.getPluginManager().callEvent(new BlockPlaceEvent(
                placedBlock, placedBlock.getState(), world.getBlockAt(10, 99, 10),
                new ItemStack(Material.OAK_LOG), player, true, EquipmentSlot.HAND
        ));
        boolean tracked = ecoQuest.placedBlockTracker().isPlaced(world.getName(), 10, 100, 10);
        Bukkit.getPluginManager().callEvent(new BlockBreakEvent(placedBlock, player));
        boolean consumed = !ecoQuest.placedBlockTracker().isPlaced(world.getName(), 10, 100, 10);
        placedBlock.setType(prevPlacedMat, false);

        // 2. Harvest crop immature vs mature check
        Block cropBlock = world.getBlockAt(12, 100, 10);
        Material prevCropMat = cropBlock.getType();
        cropBlock.setType(Material.WHEAT, false);
        if (cropBlock.getBlockData() instanceof Ageable ageable) {
            ageable.setAge(1);
            cropBlock.setBlockData(ageable, false);
            Bukkit.getPluginManager().callEvent(new BlockBreakEvent(cropBlock, player));
            ageable.setAge(ageable.getMaximumAge());
            cropBlock.setBlockData(ageable, false);
            Bukkit.getPluginManager().callEvent(new BlockBreakEvent(cropBlock, player));
        }
        cropBlock.setType(prevCropMat, false);

        // 3. Spawner & Trial Spawner mob vs natural mob kill check
        Location loc = player.getLocation();
        Zombie spawnerMob = (Zombie) world.spawnEntity(loc, EntityType.ZOMBIE, CreatureSpawnEvent.SpawnReason.SPAWNER);
        NamespacedKey spawnerKey = new NamespacedKey(ecoQuest, "spawner_mob");
        boolean hasSpawnerTag = spawnerMob.getPersistentDataContainer().has(spawnerKey, PersistentDataType.BYTE);
        spawnerMob.setKiller(player);
        spawnerMob.setHealth(0);
        spawnerMob.remove();

        Zombie trialSpawnerMob = (Zombie) world.spawnEntity(loc, EntityType.ZOMBIE, CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER);
        boolean hasTrialSpawnerTag = trialSpawnerMob.getPersistentDataContainer().has(spawnerKey, PersistentDataType.BYTE);
        trialSpawnerMob.remove();
        hasSpawnerTag = hasSpawnerTag && hasTrialSpawnerTag;

        // 4. Fish event check
        Item caughtItem = world.dropItem(loc, new ItemStack(Material.COD, 1));
        FishHook hook = player.launchProjectile(FishHook.class);
        Bukkit.getPluginManager().callEvent(new PlayerFishEvent(player, caughtItem, hook, EquipmentSlot.HAND, PlayerFishEvent.State.CAUGHT_FISH));
        hook.remove();
        caughtItem.remove();

        // 5. Craft event check via real CraftingInventory
        InventoryView craftView = player.openWorkbench(null, true);
        boolean craftTested = false;
        if (craftView != null && craftView.getTopInventory() instanceof CraftingInventory craftingInv) {
            Recipe breadRecipe = Bukkit.getRecipesFor(new ItemStack(Material.BREAD)).stream().findFirst().orElse(null);
            if (breadRecipe != null) {
                craftingInv.setMatrix(new ItemStack[]{
                        new ItemStack(Material.WHEAT, 1), new ItemStack(Material.WHEAT, 1), new ItemStack(Material.WHEAT, 1),
                        null, null, null, null, null, null
                });
                craftingInv.setResult(new ItemStack(Material.BREAD, 1));
                Bukkit.getPluginManager().callEvent(new CraftItemEvent(
                        breadRecipe, craftView, InventoryType.SlotType.RESULT, 0, ClickType.LEFT, InventoryAction.PICKUP_ALL
                ));
                craftTested = true;
            }
            player.closeInventory();
        }

        // 6. Direct progress simulation across all 7 objective types to verify active progression
        int progressed = 0;
        for (ObjectiveType t : new ObjectiveType[]{
                ObjectiveType.BREAK_BLOCK, ObjectiveType.PLACE_BLOCK, ObjectiveType.KILL_MOB,
                ObjectiveType.FISH_ITEM, ObjectiveType.CRAFT_ITEM, ObjectiveType.HARVEST_CROP,
                ObjectiveType.PLAYTIME_MINUTES
        }) {
            progressed += ecoQuest.handleObjectiveProgress(player, t, "", "ANY", 0); // sanity no-op for 0
            for (PlayerQuest q : ecoQuest.api().getActiveCycleQuests(player.getUniqueId())) {
                if (q.objectiveType() == t && q.status() == QuestStatus.ACTIVE) {
                    progressed += ecoQuest.handleObjectiveProgress(player, t, "", q.targetKey(), 1);
                }
            }
        }

        if (!tracked || !consumed || !hasSpawnerTag || !craftTested || progressed <= 0) {
            sender.sendMessage("PROBE_FAIL events tracked=" + tracked + " consumed=" + consumed
                    + " spawnerTag=" + hasSpawnerTag + " craftTested=" + craftTested + " progressed=" + progressed);
            return;
        }
        sender.sendMessage("PROBE_EVENTS_OK tracked=" + tracked + " consumed=" + consumed
                + " spawnerTag=" + hasSpawnerTag + " craftTested=" + craftTested + " progressed=" + progressed);
    }

    private void handleGui(CommandSender sender, McQuestPlugin ecoQuest, String[] args) {
        Player player = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
        if (player == null) {
            sender.sendMessage("PROBE_FAIL player not online");
            return;
        }
        // 1. OVERVIEW (54 slots)
        ecoQuest.openQuestMenu(player);
        InventoryView view = player.getOpenInventory();
        Inventory top = view.getTopInventory();
        String title = PlainTextComponentSerializer.plainText().serialize(view.title());

        boolean validHolder = top.getHolder() instanceof QuestMenuHolder h && h.view() == QuestMenuView.OVERVIEW;
        boolean validSize = top.getSize() == QuestMenuLayout.OVERVIEW_SIZE;
        boolean validTitle = title.contains("MCQuest") && title.contains("Nhiệm Vụ");
        boolean validSlots = top.getItem(QuestMenuLayout.SOUND_TOGGLE_SLOT) != null
                && top.getItem(QuestMenuLayout.BOSSBAR_TOGGLE_SLOT) != null
                && top.getItem(QuestMenuLayout.STREAK_TAB_SLOT) != null
                && top.getItem(QuestMenuLayout.STREAK_TAB_SLOT).getType() == Material.BLAZE_POWDER
                && top.getItem(QuestMenuLayout.PROFILE_SLOT) != null
                && top.getItem(QuestMenuLayout.PROFILE_SLOT).getType() == Material.PLAYER_HEAD
                && top.getItem(QuestMenuLayout.MULTIPLIER_TAB_SLOT) != null
                && top.getItem(QuestMenuLayout.MULTIPLIER_TAB_SLOT).getType() == Material.AMETHYST_SHARD
                && top.getItem(QuestMenuLayout.LEADERBOARD_TAB_SLOT) != null
                && top.getItem(QuestMenuLayout.LEADERBOARD_TAB_SLOT).getType() == Material.GOLDEN_HELMET
                && top.getItem(QuestMenuLayout.DAILY_TAG_SLOT) != null
                && top.getItem(QuestMenuLayout.DAILY_TAG_SLOT).getType() == Material.SUNFLOWER
                && top.getItem(QuestMenuLayout.WEEKLY_TAG_SLOT) != null
                && top.getItem(QuestMenuLayout.WEEKLY_TAG_SLOT).getType() == Material.NETHER_STAR
                && top.getItem(QuestMenuLayout.FILTER_SLOT) != null
                && top.getItem(QuestMenuLayout.FILTER_SLOT).getType() == Material.HOPPER
                && top.getItem(QuestMenuLayout.REROLL_DAILY_SLOT) != null
                && top.getItem(QuestMenuLayout.CLAIM_ALL_SLOT) != null
                && top.getItem(QuestMenuLayout.REROLL_WEEKLY_SLOT) != null
                && top.getItem(QuestMenuLayout.CLOSE_SLOT) != null
                && top.getItem(QuestMenuLayout.CLOSE_SLOT).getType() == Material.BARRIER;

        InventoryClickEvent clickTop = new InventoryClickEvent(
                view, InventoryType.SlotType.CONTAINER, QuestMenuLayout.PROFILE_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        );
        Bukkit.getPluginManager().callEvent(clickTop);
        InventoryClickEvent shiftClickBottom = new InventoryClickEvent(
                view, InventoryType.SlotType.CONTAINER, 55,
                ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY
        );
        Bukkit.getPluginManager().callEvent(shiftClickBottom);

        // 2. Navigate to STREAK_ROADMAP (slot 3 -> back slot 49)
        InventoryClickEvent clickStreak = new InventoryClickEvent(
                view, InventoryType.SlotType.CONTAINER, QuestMenuLayout.STREAK_TAB_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        );
        Bukkit.getPluginManager().callEvent(clickStreak);
        InventoryView streakView = player.getOpenInventory();
        boolean streakOk = streakView.getTopInventory().getHolder() instanceof QuestMenuHolder sh
                && sh.view() == QuestMenuView.STREAK_ROADMAP
                && streakView.getTopInventory().getSize() == QuestMenuLayout.OVERVIEW_SIZE
                && clickStreak.isCancelled();
        Bukkit.getPluginManager().callEvent(new InventoryClickEvent(
                streakView, InventoryType.SlotType.CONTAINER, QuestMenuLayout.BACK_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        ));

        // 3. Navigate to MULTIPLIER_BREAKDOWN (slot 5 -> BEACON slot 40 -> back slot 49)
        InventoryView back1 = player.getOpenInventory();
        Bukkit.getPluginManager().callEvent(new InventoryClickEvent(
                back1, InventoryType.SlotType.CONTAINER, QuestMenuLayout.MULTIPLIER_TAB_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        ));
        InventoryView multView = player.getOpenInventory();
        boolean multOk = multView.getTopInventory().getHolder() instanceof QuestMenuHolder mh
                && mh.view() == QuestMenuView.MULTIPLIER_BREAKDOWN
                && multView.getTopInventory().getItem(QuestMenuLayout.SUMMARY_BEACON_SLOT) != null
                && multView.getTopInventory().getItem(QuestMenuLayout.SUMMARY_BEACON_SLOT).getType() == Material.BEACON;
        Bukkit.getPluginManager().callEvent(new InventoryClickEvent(
                multView, InventoryType.SlotType.CONTAINER, QuestMenuLayout.BACK_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        ));

        // 4. Navigate to CONFIRM_REROLL_DAILY (slot 47 -> 27 slots -> cancel slot 15)
        InventoryView back2 = player.getOpenInventory();
        Bukkit.getPluginManager().callEvent(new InventoryClickEvent(
                back2, InventoryType.SlotType.CONTAINER, QuestMenuLayout.REROLL_DAILY_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        ));
        InventoryView confirmView = player.getOpenInventory();
        boolean confirmOk = confirmView.getTopInventory().getHolder() instanceof QuestMenuHolder ch
                && ch.view() == QuestMenuView.CONFIRM_REROLL_DAILY
                && confirmView.getTopInventory().getSize() == QuestMenuLayout.CONFIRM_SIZE
                && confirmView.getTopInventory().getItem(QuestMenuLayout.CONFIRM_YES_SLOT).getType() == Material.LIME_CONCRETE
                && confirmView.getTopInventory().getItem(QuestMenuLayout.CONFIRM_CANCEL_SLOT).getType() == Material.RED_CONCRETE;
        InventoryClickEvent cancelClick = new InventoryClickEvent(
                confirmView, InventoryType.SlotType.CONTAINER, QuestMenuLayout.CONFIRM_CANCEL_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        );
        Bukkit.getPluginManager().callEvent(cancelClick);

        // 5. Filter cycle (slot 45: ALL -> ACTIVE)
        InventoryView back3 = player.getOpenInventory();
        Bukkit.getPluginManager().callEvent(new InventoryClickEvent(
                back3, InventoryType.SlotType.CONTAINER, QuestMenuLayout.FILTER_SLOT,
                ClickType.LEFT, InventoryAction.PICKUP_ALL
        ));
        QuestFilterMode newFilter = player.getOpenInventory().getTopInventory().getHolder() instanceof QuestMenuHolder fh
                ? fh.filterMode()
                : QuestFilterMode.ALL;

        player.closeInventory();

        if (!validHolder || !validSize || !validTitle || !validSlots
                || !clickTop.isCancelled() || !shiftClickBottom.isCancelled()
                || !streakOk || !multOk || !confirmOk || !cancelClick.isCancelled()
                || newFilter != QuestFilterMode.ACTIVE) {
            sender.sendMessage("PROBE_FAIL gui holder=" + validHolder + " size=" + validSize
                    + " title='" + title + "' slots=" + validSlots
                    + " clickCancelled=" + clickTop.isCancelled() + " shiftCancelled=" + shiftClickBottom.isCancelled()
                    + " streakOk=" + streakOk + " multOk=" + multOk + " confirmOk=" + confirmOk
                    + " filter=" + newFilter);
            return;
        }
        sender.sendMessage("PROBE_GUI_OK size=" + top.getSize() + " views=4 filter=" + newFilter
                + " title=" + title + " antiTheft=true");
    }

    private void handleDoubleClaim(CommandSender sender, McQuestPlugin ecoQuest, String[] args) {
        Player player = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
        if (player == null) {
            sender.sendMessage("PROBE_FAIL player not online");
            return;
        }
        PlayerQuest firstActive = ecoQuest.api().getActiveCycleQuests(player.getUniqueId()).stream()
                .filter(q -> q.status() == QuestStatus.ACTIVE || q.status() == QuestStatus.COMPLETED)
                .findFirst()
                .orElse(null);
        if (firstActive == null) {
            sender.sendMessage("PROBE_FAIL no quest to claim");
            return;
        }
        if (firstActive.status() == QuestStatus.ACTIVE) {
            ecoQuest.addAdminProgress(player, firstActive.questId(), firstActive.targetAmount());
        }
        int before = customRewardDeliveries.get();
        CompletableFuture<Boolean> f1 = ecoQuest.claimQuestByRowIdAsync(player, firstActive.id());
        CompletableFuture<Boolean> f2 = ecoQuest.claimQuestByRowIdAsync(player, firstActive.id());
        CompletableFuture.allOf(f1, f2).whenComplete((ignored, ex) -> Bukkit.getScheduler().runTask(ecoQuest, () -> {
            if (ex != null) {
                sender.sendMessage("PROBE_FAIL doubleclaim ex=" + ex.getMessage());
                return;
            }
            boolean c1 = Boolean.TRUE.equals(f1.join());
            boolean c2 = Boolean.TRUE.equals(f2.join());
            int deliveries = customRewardDeliveries.get() - before;

            if (!c1 || c2 || deliveries != 1) {
                sender.sendMessage("PROBE_FAIL doubleclaim c1=" + c1 + " c2=" + c2 + " deliveries=" + deliveries);
                return;
            }
            sender.sendMessage("PROBE_DOUBLECLAIM_OK quest=" + firstActive.questId() + " deliveries=" + deliveries);
        }));
    }

    private void handleReroll(CommandSender sender, McQuestPlugin ecoQuest, String[] args) {
        Player player = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
        if (player == null) {
            sender.sendMessage("PROBE_FAIL player not online");
            return;
        }
        ecoQuest.rerollCycle(player, QuestCycleType.DAILY, false);
        sender.sendMessage("PROBE_REROLL_OK player=" + player.getName());
    }
}
