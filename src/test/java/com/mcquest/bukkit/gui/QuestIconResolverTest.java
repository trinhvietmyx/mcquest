package com.mcquest.bukkit.gui;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.QuestStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestIconResolverTest {

    @Test
    void resolvesIconsAcrossAllObjectiveTypesAndStatusOverrides() {
        assertEquals("ORANGE_CANDLE", QuestIconResolver.resolveMaterialName(ObjectiveType.BREAK_BLOCK, "OAK_LOG", QuestStatus.CLAIMING));
        assertEquals("LIME_DYE", QuestIconResolver.resolveMaterialName(ObjectiveType.KILL_MOB, "ZOMBIE", QuestStatus.CLAIMED));

        assertEquals("DIAMOND_ORE", QuestIconResolver.resolveMaterialName(ObjectiveType.BREAK_BLOCK, "DIAMOND_ORE", QuestStatus.ACTIVE));
        assertEquals("IRON_PICKAXE", QuestIconResolver.resolveMaterialName(ObjectiveType.BREAK_BLOCK, "UNKNOWN_BLOCK", QuestStatus.ACTIVE));
        assertEquals("COBBLESTONE", QuestIconResolver.resolveMaterialName(ObjectiveType.PLACE_BLOCK, "COBBLESTONE", QuestStatus.ACTIVE));
        assertEquals("ZOMBIE_HEAD", QuestIconResolver.resolveMaterialName(ObjectiveType.KILL_MOB, "ZOMBIE", QuestStatus.COMPLETED));
        assertEquals("SKELETON_SKULL", QuestIconResolver.resolveMaterialName(ObjectiveType.KILL_MOB, "SKELETON", QuestStatus.ACTIVE));
        assertEquals("CREEPER_HEAD", QuestIconResolver.resolveMaterialName(ObjectiveType.KILL_MOB, "CREEPER", QuestStatus.ACTIVE));
        assertEquals("IRON_SWORD", QuestIconResolver.resolveMaterialName(ObjectiveType.KILL_MOB, "PIG", QuestStatus.ACTIVE));
        assertEquals("FISHING_ROD", QuestIconResolver.resolveMaterialName(ObjectiveType.FISH_ITEM, "ANY", QuestStatus.ACTIVE));
        assertEquals("BREAD", QuestIconResolver.resolveMaterialName(ObjectiveType.CRAFT_ITEM, "BREAD", QuestStatus.ACTIVE));
        assertEquals("CARROT", QuestIconResolver.resolveMaterialName(ObjectiveType.HARVEST_CROP, "CARROTS", QuestStatus.ACTIVE));
        assertEquals("POTATO", QuestIconResolver.resolveMaterialName(ObjectiveType.HARVEST_CROP, "POTATOES", QuestStatus.ACTIVE));
        assertEquals("SWEET_BERRIES", QuestIconResolver.resolveMaterialName(ObjectiveType.HARVEST_CROP, "SWEET_BERRY_BUSH", QuestStatus.ACTIVE));
        assertEquals("CLOCK", QuestIconResolver.resolveMaterialName(ObjectiveType.PLAYTIME_MINUTES, "ONLINE", QuestStatus.ACTIVE));
        assertEquals("IRON_INGOT", QuestIconResolver.resolveMaterialName(ObjectiveType.SMELT_ITEM, "IRON_INGOT", QuestStatus.ACTIVE));
        assertEquals("FURNACE", QuestIconResolver.resolveMaterialName(ObjectiveType.SMELT_ITEM, "ANY", QuestStatus.ACTIVE));
        assertEquals("WHEAT", QuestIconResolver.resolveMaterialName(ObjectiveType.BREED_MOB, "COW", QuestStatus.ACTIVE));
        assertEquals("BONE", QuestIconResolver.resolveMaterialName(ObjectiveType.TAME_MOB, "WOLF", QuestStatus.ACTIVE));
        assertEquals("COD", QuestIconResolver.resolveMaterialName(ObjectiveType.TAME_MOB, "CAT", QuestStatus.ACTIVE));
        assertEquals("ENCHANTED_BOOK", QuestIconResolver.resolveMaterialName(ObjectiveType.CUSTOM, "BOSS", QuestStatus.ACTIVE));

        // Multi-target and #TAG mappings
        assertEquals("OAK_LOG", QuestIconResolver.resolveMaterialName(ObjectiveType.BREAK_BLOCK, "#LOGS", QuestStatus.ACTIVE));
        assertEquals("IRON_ORE", QuestIconResolver.resolveMaterialName(ObjectiveType.BREAK_BLOCK, "#ORES", QuestStatus.ACTIVE));
        assertEquals("BIRCH_LOG", QuestIconResolver.resolveMaterialName(ObjectiveType.BREAK_BLOCK, "BIRCH_LOG,OAK_LOG", QuestStatus.ACTIVE));
    }
}
