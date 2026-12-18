package com.mcquest.service;

import com.mcquest.api.ObjectiveType;
import com.mcquest.config.McQuestConfig;
import com.mcquest.model.ComputedReward;
import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.RewardItemSpec;
import com.mcquest.model.RewardSpec;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DynamicRewardCalculatorTest {

    @Test
    void scalesRewardsByDifficultyStreakPermissionAndRespectsInflationCap() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
        StreakService streakService = new StreakService(clock);
        DynamicRewardCalculator calc = new DynamicRewardCalculator(streakService, () -> 0.5);

        McQuestConfig config = new McQuestConfig(
                "vi", ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY,
                3, 2, 1, 1, true, 1, 0.05, 0.50, 2.50, 2, FullInventoryPolicy.DROP,
                Map.of(QuestDifficulty.EASY, 1.0, QuestDifficulty.MEDIUM, 1.35, QuestDifficulty.HARD, 1.85),
                true, 0.05, 0.70,
                Map.of("vip", 1.15, "mvp", 1.35),
                true, 1024, true, true, 60, "Title"
        );

        QuestDefinition hardQuest = new QuestDefinition(
                "hard_q", "Hard", "Desc", QuestCycleType.WEEKLY, QuestDifficulty.HARD, 10,
                new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "DIAMOND_ORE", 10),
                new RewardSpec(100.0, 200.0, List.of(new RewardItemSpec("DIAMOND", 2)), List.of())
        );

        // Permission resolution picks highest tier (mvp = 1.35)
        double boost = calc.resolvePermissionBooster(config, perm ->
                perm.equals("mcquest.boost.vip") || perm.equals("mcquest.boost.mvp"));
        assertEquals(1.35, boost, 0.0001);

        // Uncapped: 1.85 * 1.20 (4 streak days) * 1.35 * 0.95 (1 prior claim) = 2.84715 -> capped at 2.50
        ComputedReward capped = calc.calculate(hardQuest, 4, boost, 1, config);
        assertEquals(2.50, capped.totalMultiplier(), 0.0001);
        // Base midpoint (100 + 200*0.5? no: 100 + (200-100)*0.5 = 150) * 2.50 = 375.00
        assertEquals(375.00, capped.moneyAmount(), 0.0001);

        // Diminishing floor check at high claims count (min-factor = 0.70)
        QuestDefinition easyQuest = new QuestDefinition(
                "easy_q", "Easy", "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "STONE", 10),
                new RewardSpec(100.0, 100.0, List.of(), List.of())
        );
        ComputedReward diminished = calc.calculate(easyQuest, 0, 1.0, 20, config);
        assertEquals(0.70, diminished.totalMultiplier(), 0.0001);
        assertEquals(70.00, diminished.moneyAmount(), 0.0001);
    }
}
