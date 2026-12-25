package com.mcquest.config;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.RewardItemSpec;
import com.mcquest.model.RewardSpec;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Loads and validates config.yml and quests.yml with detailed key-level error reporting.
 */
public final class ConfigLoader {

    public LoadedBundle load(Path configPath, Path questsPath) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        YamlConfiguration mainYaml = parseYaml(configPath, "config.yml", errors);
        YamlConfiguration questsYaml = parseYaml(questsPath, "quests.yml", errors);

        if (!errors.isEmpty()) {
            throw new ConfigValidationException(errors);
        }

        McQuestConfig config = parseMainConfig(mainYaml, errors, warnings);
        QuestPoolConfig pool = parseQuestPool(questsYaml, errors, warnings);

        if (config != null && pool != null) {
            if (pool.byCycle(QuestCycleType.DAILY).size() < config.dailyCount()) {
                warnings.add("quests.yml only has " + pool.byCycle(QuestCycleType.DAILY).size()
                        + " DAILY quests while cycle.daily-count is " + config.dailyCount());
            }
            if (pool.byCycle(QuestCycleType.WEEKLY).size() < config.weeklyCount()) {
                warnings.add("quests.yml only has " + pool.byCycle(QuestCycleType.WEEKLY).size()
                        + " WEEKLY quests while cycle.weekly-count is " + config.weeklyCount());
            }
        }

        if (!errors.isEmpty()) {
            throw new ConfigValidationException(errors);
        }
        return new LoadedBundle(config, pool, List.copyOf(warnings));
    }

    private YamlConfiguration parseYaml(Path path, String label, List<String> errors) {
        YamlConfiguration yaml = new YamlConfiguration();
        if (!Files.exists(path)) {
            errors.add(label + ": missing file at " + path);
            return yaml;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            yaml.load(reader);
        } catch (IOException | InvalidConfigurationException ex) {
            errors.add(label + ": invalid YAML (" + ex.getMessage() + ")");
        }
        return yaml;
    }

    private McQuestConfig parseMainConfig(YamlConfiguration yaml, List<String> errors, List<String> warnings) {
        String language = yaml.getString("language", "vi").trim().toLowerCase(Locale.ROOT);
        if (!language.equals("vi") && !language.equals("en")) {
            warnings.add("config.yml: unsupported language '" + language + "', falling back to 'vi'");
            language = "vi";
        }

        String tzRaw = yaml.getString("cycle.timezone", "Asia/Ho_Chi_Minh");
        ZoneId timezone = ZoneId.of("Asia/Ho_Chi_Minh");
        try {
            timezone = ZoneId.of(tzRaw);
        } catch (DateTimeException ex) {
            errors.add("config.yml: cycle.timezone invalid '" + tzRaw + "'");
        }

        int dailyResetHour = yaml.getInt("cycle.daily-reset-hour", 0);
        if (dailyResetHour < 0 || dailyResetHour > 23) {
            errors.add("config.yml: cycle.daily-reset-hour must be between 0 and 23");
        }

        DayOfWeek weeklyResetDay = DayOfWeek.MONDAY;
        String dayRaw = yaml.getString("cycle.weekly-reset-day", "MONDAY").trim().toUpperCase(Locale.ROOT);
        try {
            weeklyResetDay = DayOfWeek.valueOf(dayRaw);
        } catch (IllegalArgumentException ex) {
            errors.add("config.yml: cycle.weekly-reset-day invalid '" + dayRaw + "'");
        }

        int dailyCount = positiveInt(yaml, "cycle.daily-count", 3, 1, errors);
        int weeklyCount = positiveInt(yaml, "cycle.weekly-count", 2, 1, errors);
        int dailyRerolls = nonNegativeInt(yaml, "cycle.daily-rerolls", 1, errors);
        int weeklyRerolls = nonNegativeInt(yaml, "cycle.weekly-rerolls", 1, errors);

        boolean streakEnabled = yaml.getBoolean("streak.enabled", true);
        int streakReq = positiveInt(yaml, "streak.required-daily-completions", 1, 1, errors);
        double streakBonusPerDay = nonNegativeDouble(yaml, "streak.bonus-per-day", 0.05, errors);
        double maxStreakBonus = nonNegativeDouble(yaml, "streak.max-streak-bonus", 0.50, errors);

        double maxTotalMultiplier = positiveDouble(yaml, "rewards.max-total-multiplier", 3.00, errors);
        int roundDecimals = nonNegativeInt(yaml, "rewards.round-money-decimals", 2, errors);
        if (roundDecimals > 4) {
            errors.add("config.yml: rewards.round-money-decimals must be <= 4");
        }

        FullInventoryPolicy invPolicy = FullInventoryPolicy.DROP;
        String policyRaw = yaml.getString("rewards.full-inventory-policy", "DROP").trim().toUpperCase(Locale.ROOT);
        try {
            invPolicy = FullInventoryPolicy.valueOf(policyRaw);
        } catch (IllegalArgumentException ex) {
            errors.add("config.yml: rewards.full-inventory-policy must be DROP or REQUIRE_SPACE");
        }

        Map<QuestDifficulty, Double> diffMultipliers = new EnumMap<>(QuestDifficulty.class);
        diffMultipliers.put(QuestDifficulty.EASY, positiveDouble(yaml, "rewards.difficulty-multipliers.EASY", 1.00, errors));
        diffMultipliers.put(QuestDifficulty.MEDIUM, positiveDouble(yaml, "rewards.difficulty-multipliers.MEDIUM", 1.35, errors));
        diffMultipliers.put(QuestDifficulty.HARD, positiveDouble(yaml, "rewards.difficulty-multipliers.HARD", 1.85, errors));

        boolean dimEnabled = yaml.getBoolean("rewards.diminishing-returns.enabled", true);
        double dimStep = nonNegativeDouble(yaml, "rewards.diminishing-returns.step-per-claim", 0.05, errors);
        double dimMin = positiveDouble(yaml, "rewards.diminishing-returns.min-factor", 0.70, errors);
        if (dimMin > 1.0) {
            errors.add("config.yml: rewards.diminishing-returns.min-factor must be <= 1.0");
        }

        Map<String, Double> permBoosters = new LinkedHashMap<>();
        ConfigurationSection boostSection = yaml.getConfigurationSection("rewards.permission-boosters");
        if (boostSection != null) {
            for (String tier : boostSection.getKeys(false)) {
                double val = boostSection.getDouble(tier, -1.0);
                if (val <= 0.0) {
                    warnings.add("config.yml: rewards.permission-boosters." + tier + " must be > 0; ignoring invalid tier");
                } else {
                    permBoosters.put(tier.trim().toLowerCase(Locale.ROOT), val);
                }
            }
        }

        boolean ignorePlaced = yaml.getBoolean("anti-exploit.ignore-placed-blocks", true);
        int placedLimit = positiveInt(yaml, "anti-exploit.placed-block-cache-limit", 16384, 64, errors);
        boolean ignoreSpawner = yaml.getBoolean("anti-exploit.ignore-spawner-mobs", true);
        boolean requireMature = yaml.getBoolean("anti-exploit.require-mature-crops", true);
        boolean ignoreCreative = yaml.getBoolean("anti-exploit.ignore-creative-mode", true);
        boolean trackPistonMoves = yaml.getBoolean("anti-exploit.track-piston-moves", true);
        boolean ignoreAfkPlaytime = yaml.getBoolean("anti-exploit.ignore-afk-playtime", true);
        int afkTimeoutSeconds = yaml.getInt("anti-exploit.afk-timeout-seconds", 300);
        if (afkTimeoutSeconds < 30 || afkTimeoutSeconds > 86400) {
            errors.add("config.yml: anti-exploit.afk-timeout-seconds must be between 30 and 86400");
        }
        int playtimeInterval = positiveInt(yaml, "playtime.check-interval-seconds", 60, 5, errors);
        String defaultGuiTitle = "en".equals(language)
                ? "<gradient:#10b981:#f59e0b><bold>✦ MCQuest</bold></gradient> <dark_gray>┃</dark_gray> <gray>Survival Quests</gray>"
                : "<gradient:#10b981:#f59e0b><bold>✦ MCQuest</bold></gradient> <dark_gray>┃</dark_gray> <gray>Nhiệm Vụ Survival</gray>";
        String guiTitle = yaml.getString("gui.title", defaultGuiTitle);
        if (guiTitle.isBlank()) {
            errors.add("config.yml: gui.title cannot be blank");
        }
        boolean soundsEnabled = yaml.getBoolean("gui.sounds-enabled", true);
        boolean bossbarEnabled = yaml.getBoolean("gui.bossbar-enabled", true);
        int bossbarDurationSeconds = yaml.getInt("gui.bossbar-duration-seconds", 4);
        if (bossbarDurationSeconds < 1 || bossbarDurationSeconds > 30) {
            errors.add("config.yml: gui.bossbar-duration-seconds must be between 1 and 30");
        }
        boolean titleOnComplete = yaml.getBoolean("gui.title-on-complete", true);
        int progressFeedbackCooldownMs = yaml.getInt("gui.progress-feedback-cooldown-ms", 750);
        if (progressFeedbackCooldownMs < 0 || progressFeedbackCooldownMs > 10000) {
            errors.add("config.yml: gui.progress-feedback-cooldown-ms must be between 0 and 10000");
        }
        int maxRetainedBackups = yaml.getInt("backup.max-retained-files", 10);
        if (maxRetainedBackups < 0 || maxRetainedBackups > 1000) {
            errors.add("config.yml: backup.max-retained-files must be between 0 and 1000");
        }

        if (!errors.isEmpty()) {
            return null;
        }
        return new McQuestConfig(
                language,
                timezone,
                dailyResetHour,
                weeklyResetDay,
                dailyCount,
                weeklyCount,
                dailyRerolls,
                weeklyRerolls,
                streakEnabled,
                streakReq,
                streakBonusPerDay,
                maxStreakBonus,
                maxTotalMultiplier,
                roundDecimals,
                invPolicy,
                diffMultipliers,
                dimEnabled,
                dimStep,
                dimMin,
                permBoosters,
                ignorePlaced,
                placedLimit,
                ignoreSpawner,
                requireMature,
                playtimeInterval,
                guiTitle,
                soundsEnabled,
                bossbarEnabled,
                bossbarDurationSeconds,
                titleOnComplete,
                ignoreCreative,
                trackPistonMoves,
                ignoreAfkPlaytime,
                afkTimeoutSeconds,
                progressFeedbackCooldownMs,
                maxRetainedBackups
        );
    }

    private QuestPoolConfig parseQuestPool(YamlConfiguration yaml, List<String> errors, List<String> warnings) {
        ConfigurationSection root = yaml.getConfigurationSection("quests");
        if (root == null) {
            errors.add("quests.yml: missing top-level 'quests' section");
            return null;
        }

        Map<String, QuestDefinition> result = new LinkedHashMap<>();
        for (String questId : root.getKeys(false)) {
            ConfigurationSection qSec = root.getConfigurationSection(questId);
            if (qSec == null) {
                errors.add("quests.yml: quests." + questId + " must be a mapping");
                continue;
            }
            String prefix = "quests.yml: quests." + questId;
            String name = qSec.getString("name", "").trim();
            if (name.isEmpty()) {
                errors.add(prefix + ".name is required");
            }
            String description = qSec.getString("description", "").trim();

            QuestCycleType cycle = null;
            String cycleRaw = qSec.getString("cycle", "").trim().toUpperCase(Locale.ROOT);
            try {
                cycle = QuestCycleType.valueOf(cycleRaw);
            } catch (IllegalArgumentException ex) {
                errors.add(prefix + ".cycle must be DAILY or WEEKLY");
            }

            QuestDifficulty difficulty = null;
            String diffRaw = qSec.getString("difficulty", "EASY").trim().toUpperCase(Locale.ROOT);
            try {
                difficulty = QuestDifficulty.valueOf(diffRaw);
            } catch (IllegalArgumentException ex) {
                errors.add(prefix + ".difficulty must be EASY, MEDIUM, or HARD");
            }

            int weight = qSec.getInt("weight", 1);
            if (weight <= 0) {
                errors.add(prefix + ".weight must be > 0");
            }

            String objTypeRaw = qSec.getString("objective.type", "").trim();
            ObjectiveType objType = null;
            if (objTypeRaw.isEmpty()) {
                errors.add(prefix + ".objective.type is required");
            } else {
                objType = ObjectiveType.fromConfig(objTypeRaw);
                if (objType == ObjectiveType.CUSTOM && !objTypeRaw.equalsIgnoreCase("CUSTOM")) {
                    warnings.add(prefix + ".objective.type '" + objTypeRaw + "' treated as CUSTOM objective (verify spelling or register a custom ObjectiveHandler)");
                }
            }

            List<String> targetList = qSec.getStringList("objective.targets");
            String objTarget;
            if (!targetList.isEmpty()) {
                List<String> normalizedTokens = new ArrayList<>();
                for (String token : targetList) {
                    if (token != null && !token.trim().isEmpty()) {
                        normalizedTokens.add(token.trim().toUpperCase(Locale.ROOT));
                    }
                }
                objTarget = String.join(",", normalizedTokens);
            } else {
                objTarget = qSec.getString("objective.target", "").trim().toUpperCase(Locale.ROOT);
            }
            if (objTarget.isEmpty()) {
                errors.add(prefix + ".objective.target is required");
            }

            int objAmount = qSec.getInt("objective.amount", 0);
            if (objAmount <= 0) {
                errors.add(prefix + ".objective.amount must be > 0");
            }

            double moneyMin = qSec.getDouble("reward.money-min", 0.0);
            double moneyMax = qSec.getDouble("reward.money-max", moneyMin);
            if (moneyMin < 0 || moneyMax < 0 || moneyMax < moneyMin) {
                errors.add(prefix + ".reward money range is invalid (" + moneyMin + ".." + moneyMax + ")");
            }

            List<RewardItemSpec> items = new ArrayList<>();
            List<?> rawItems = qSec.getList("reward.items");
            if (rawItems != null) {
                for (Object rawEntry : rawItems) {
                    if (rawEntry instanceof String itemRaw) {
                        parseLegacyRewardItem(itemRaw, prefix, items, errors);
                    } else if (rawEntry instanceof Map<?, ?> mapEntry) {
                        parseRichRewardItem(mapEntry, prefix, items, errors);
                    } else if (rawEntry != null) {
                        errors.add(prefix + ".reward.items invalid entry '" + rawEntry + "'");
                    }
                }
            }

            List<String> commands = qSec.getStringList("reward.commands");

            if (cycle != null && difficulty != null && objType != null
                    && !name.isEmpty() && !objTarget.isEmpty() && objAmount > 0
                    && weight > 0 && moneyMin >= 0 && moneyMax >= moneyMin) {
                ObjectiveSpec objSpec = new ObjectiveSpec(
                        objType,
                        objType == ObjectiveType.CUSTOM ? objTypeRaw.toUpperCase(Locale.ROOT) : "",
                        objTarget,
                        objAmount
                );
                RewardSpec rewardSpec = new RewardSpec(moneyMin, moneyMax, items, commands);
                result.put(questId, new QuestDefinition(questId, name, description, cycle, difficulty, weight, objSpec, rewardSpec));
            }
        }

        if (result.isEmpty() && errors.isEmpty()) {
            warnings.add("quests.yml: quest pool is empty");
        }
        return new QuestPoolConfig(result);
    }

    private void parseLegacyRewardItem(String itemRaw, String prefix, List<RewardItemSpec> items, List<String> errors) {
        String[] parts = itemRaw.split(":", 2);
        if (parts.length != 2) {
            errors.add(prefix + ".reward.items invalid entry '" + itemRaw + "', expected MATERIAL:AMOUNT");
            return;
        }
        String matName = parts[0].trim().toUpperCase(Locale.ROOT);
        Material mat = matchValidItemMaterial(matName);
        if (mat == null) {
            errors.add(prefix + ".reward.items unknown item material '" + matName + "'");
            return;
        }
        int qty;
        try {
            qty = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException ex) {
            errors.add(prefix + ".reward.items invalid amount in '" + itemRaw + "'");
            return;
        }
        if (qty <= 0) {
            errors.add(prefix + ".reward.items amount must be > 0 in '" + itemRaw + "'");
            return;
        }
        items.add(new RewardItemSpec(mat.name(), qty));
    }

    private void parseRichRewardItem(Map<?, ?> mapEntry, String prefix, List<RewardItemSpec> items, List<String> errors) {
        Object matObj = mapEntry.get("material");
        String matName = matObj == null ? "" : String.valueOf(matObj).trim().toUpperCase(Locale.ROOT);
        Material mat = matchValidItemMaterial(matName);
        if (mat == null) {
            errors.add(prefix + ".reward.items unknown item material '" + matName + "'");
            return;
        }

        int qty = 1;
        Object amountObj = mapEntry.get("amount");
        if (amountObj != null) {
            try {
                qty = Integer.parseInt(String.valueOf(amountObj).trim());
            } catch (NumberFormatException ex) {
                errors.add(prefix + ".reward.items invalid amount '" + amountObj + "' for " + matName);
                return;
            }
        }
        if (qty <= 0) {
            errors.add(prefix + ".reward.items amount must be > 0 for " + matName);
            return;
        }

        Object nameObj = mapEntry.get("name");
        String displayName = nameObj == null ? null : String.valueOf(nameObj);

        List<String> lore = new ArrayList<>();
        Object loreObj = mapEntry.get("lore");
        if (loreObj instanceof List<?> rawLore) {
            for (Object line : rawLore) {
                if (line != null) {
                    lore.add(String.valueOf(line));
                }
            }
        }

        Map<String, Integer> enchantments = new LinkedHashMap<>();
        Object enchObj = mapEntry.get("enchantments");
        if (enchObj instanceof Map<?, ?> rawEnch) {
            for (Map.Entry<?, ?> e : rawEnch.entrySet()) {
                if (e.getKey() == null) continue;
                String enchKey = String.valueOf(e.getKey()).trim().toLowerCase(Locale.ROOT);
                int level;
                try {
                    level = Integer.parseInt(String.valueOf(e.getValue()).trim());
                } catch (NumberFormatException ex) {
                    errors.add(prefix + ".reward.items invalid enchantment level for '" + enchKey + "'");
                    continue;
                }
                if (level <= 0) {
                    errors.add(prefix + ".reward.items enchantment level must be > 0 for '" + enchKey + "'");
                    continue;
                }
                enchantments.put(enchKey, level);
            }
        }

        Integer customModelData = null;
        Object cmdObj = mapEntry.get("custom-model-data");
        if (cmdObj != null) {
            try {
                int parsedCmd = Integer.parseInt(String.valueOf(cmdObj).trim());
                if (parsedCmd < 0) {
                    errors.add(prefix + ".reward.items custom-model-data must be >= 0 for " + matName);
                    return;
                }
                customModelData = parsedCmd;
            } catch (NumberFormatException ex) {
                errors.add(prefix + ".reward.items invalid custom-model-data '" + cmdObj + "' for " + matName);
                return;
            }
        }

        items.add(new RewardItemSpec(mat.name(), qty, displayName, lore, enchantments, customModelData));
    }

    private Material matchValidItemMaterial(String matName) {
        if (matName == null || matName.isEmpty()) {
            return null;
        }
        Material mat = Material.matchMaterial(matName);
        boolean valid = mat != null && mat != Material.AIR && !mat.name().startsWith("LEGACY_")
                && (org.bukkit.Bukkit.getServer() == null || mat.isItem());
        return valid ? mat : null;
    }

    private int positiveInt(YamlConfiguration yaml, String key, int def, int min, List<String> errors) {
        int val = yaml.getInt(key, def);
        if (val < min) {
            errors.add("config.yml: " + key + " must be >= " + min + " (got " + val + ")");
        }
        return val;
    }

    private int nonNegativeInt(YamlConfiguration yaml, String key, int def, List<String> errors) {
        int val = yaml.getInt(key, def);
        if (val < 0) {
            errors.add("config.yml: " + key + " must be >= 0 (got " + val + ")");
        }
        return val;
    }

    private double positiveDouble(YamlConfiguration yaml, String key, double def, List<String> errors) {
        double val = yaml.getDouble(key, def);
        if (val <= 0.0 || Double.isNaN(val) || Double.isInfinite(val)) {
            errors.add("config.yml: " + key + " must be > 0 (got " + val + ")");
        }
        return val;
    }

    private double nonNegativeDouble(YamlConfiguration yaml, String key, double def, List<String> errors) {
        double val = yaml.getDouble(key, def);
        if (val < 0.0 || Double.isNaN(val) || Double.isInfinite(val)) {
            errors.add("config.yml: " + key + " must be >= 0 (got " + val + ")");
        }
        return val;
    }

    public record LoadedBundle(McQuestConfig config, QuestPoolConfig pool, List<String> warnings) {
    }
}
