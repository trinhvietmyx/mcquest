package com.ecoquest.bukkit.gui;

import com.ecoquest.api.ObjectiveType;
import com.ecoquest.model.QuestStatus;
import java.util.Locale;

/**
 * Pure Java icon resolver mapping quest objective types, targets, and statuses to Material names.
 */
public final class QuestIconResolver {
    private QuestIconResolver() {
    }

    public static String resolveMaterialName(ObjectiveType type, String targetKey, QuestStatus status) {
        if (status == QuestStatus.CLAIMING) {
            return "ORANGE_CANDLE";
        }
        if (status == QuestStatus.CLAIMED) {
            return "LIME_DYE";
        }

        String target = targetKey == null ? "" : targetKey.trim().toUpperCase(Locale.ROOT);
        if (type == null) {
            return "PAPER";
        }

        return switch (type) {
            case BREAK_BLOCK -> switch (target) {
                case "OAK_LOG", "BIRCH_LOG", "SPRUCE_LOG", "JUNGLE_LOG", "ACACIA_LOG", "DARK_OAK_LOG", "MANGROVE_LOG", "CHERRY_LOG" -> target;
                case "IRON_ORE", "GOLD_ORE", "DIAMOND_ORE", "COAL_ORE", "COPPER_ORE", "EMERALD_ORE", "LAPIS_ORE", "REDSTONE_ORE" -> target;
                case "STONE", "COBBLESTONE", "DEEPSLATE", "OBSIDIAN", "NETHERRACK" -> target;
                default -> "IRON_PICKAXE";
            };
            case PLACE_BLOCK -> switch (target) {
                case "COBBLESTONE", "STONE", "OAK_PLANKS", "GLASS", "BRICKS", "TORCH" -> target;
                default -> "BRICKS";
            };
            case KILL_MOB -> switch (target) {
                case "ZOMBIE" -> "ZOMBIE_HEAD";
                case "SKELETON" -> "SKELETON_SKULL";
                case "CREEPER" -> "CREEPER_HEAD";
                case "ENDERMAN" -> "ENDER_PEARL";
                case "SPIDER", "CAVE_SPIDER" -> "SPIDER_EYE";
                case "BLAZE" -> "BLAZE_ROD";
                case "WITHER_SKELETON" -> "WITHER_SKELETON_SKULL";
                default -> "IRON_SWORD";
            };
            case FISH_ITEM -> switch (target) {
                case "COD", "SALMON", "PUFFERFISH", "TROPICAL_FISH" -> target;
                default -> "FISHING_ROD";
            };
            case CRAFT_ITEM -> switch (target) {
                case "BREAD", "TORCH", "CHEST", "FURNACE", "OAK_PLANKS", "STICK", "SHIELD" -> target;
                default -> "CRAFTING_TABLE";
            };
            case HARVEST_CROP -> switch (target) {
                case "WHEAT" -> "WHEAT";
                case "CARROTS" -> "CARROT";
                case "POTATOES" -> "POTATO";
                case "BEETROOTS" -> "BEETROOT";
                case "NETHER_WART" -> "NETHER_WART";
                case "COCOA" -> "COCOA_BEANS";
                case "SWEET_BERRY_BUSH" -> "SWEET_BERRIES";
                default -> "GOLDEN_HOE";
            };
            case PLAYTIME_MINUTES -> "CLOCK";
            case CUSTOM -> "ENCHANTED_BOOK";
        };
    }
}
