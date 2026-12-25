package com.mcquest.bukkit.gui;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.QuestStatus;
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

        String target = normalizeTargetToken(targetKey);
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
            case SMELT_ITEM -> switch (target) {
                case "IRON_INGOT", "GOLD_INGOT", "COPPER_INGOT", "NETHERITE_SCRAP", "GLASS", "STONE", "CHARCOAL", "BRICK" -> target;
                default -> "FURNACE";
            };
            case BREED_MOB -> switch (target) {
                case "COW", "SHEEP" -> "WHEAT";
                case "PIG" -> "CARROT";
                case "CHICKEN" -> "WHEAT_SEEDS";
                case "WOLF" -> "BONE";
                default -> "GOLDEN_CARROT";
            };
            case TAME_MOB -> switch (target) {
                case "WOLF" -> "BONE";
                case "CAT", "OCELOT" -> "COD";
                case "PARROT" -> "WHEAT_SEEDS";
                case "HORSE", "DONKEY", "MULE", "LLAMA" -> "GOLDEN_APPLE";
                default -> "LEAD";
            };
            case CUSTOM -> "ENCHANTED_BOOK";
        };
    }

    private static String normalizeTargetToken(String rawTarget) {
        if (rawTarget == null || rawTarget.isBlank()) {
            return "";
        }
        String first = rawTarget.split(",", 2)[0].trim().toUpperCase(Locale.ROOT);
        return switch (first) {
            case "#LOGS" -> "OAK_LOG";
            case "#ORES" -> "IRON_ORE";
            case "#PLANKS" -> "OAK_PLANKS";
            case "#WOOL" -> "WHITE_WOOL";
            case "#CROPS" -> "WHEAT";
            case "#FISHES" -> "COD";
            default -> first;
        };
    }
}
