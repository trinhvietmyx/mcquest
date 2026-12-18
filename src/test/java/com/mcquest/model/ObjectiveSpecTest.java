package com.mcquest.model;

import com.mcquest.api.ObjectiveType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ObjectiveSpecTest {

    @Test
    void matchesCommaSeparatedTargetsAndBuiltinTags() {
        ObjectiveSpec multi = new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "OAK_LOG,BIRCH_LOG", 10);
        assertTrue(multi.matchesTarget("OAK_LOG"));
        assertTrue(multi.matchesTarget("birch_log"));
        assertFalse(multi.matchesTarget("SPRUCE_LOG"));

        ObjectiveSpec logs = new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "#LOGS", 10);
        assertTrue(logs.matchesTarget("OAK_LOG"));
        assertTrue(logs.matchesTarget("STRIPPED_SPRUCE_LOG"));
        assertTrue(logs.matchesTarget("CRIMSON_STEM"));
        assertFalse(logs.matchesTarget("OAK_PLANKS"));

        ObjectiveSpec ores = new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "#ORES", 10);
        assertTrue(ores.matchesTarget("IRON_ORE"));
        assertTrue(ores.matchesTarget("DEEPSLATE_DIAMOND_ORE"));
        assertTrue(ores.matchesTarget("ANCIENT_DEBRIS"));
        assertFalse(ores.matchesTarget("STONE"));

        ObjectiveSpec crops = new ObjectiveSpec(ObjectiveType.HARVEST_CROP, "", "#CROPS", 10);
        assertTrue(crops.matchesTarget("WHEAT"));
        assertTrue(crops.matchesTarget("SWEET_BERRY_BUSH"));
        assertFalse(crops.matchesTarget("DIRT"));

        ObjectiveSpec fishes = new ObjectiveSpec(ObjectiveType.FISH_ITEM, "", "#FISHES", 5);
        assertTrue(fishes.matchesTarget("SALMON"));
        assertFalse(fishes.matchesTarget("LEATHER_BOOTS"));
    }
}
