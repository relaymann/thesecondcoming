package dev.secondcoming.influence;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverworldActivityRulesTest {
    @Test
    void classifiesZeroOneAndTwoNearbyPlayers() {
        assertEquals(OverworldActivityRules.Activity.ISOLATED,
            OverworldActivityRules.classifyNearbyCount(0));
        assertEquals(OverworldActivityRules.Activity.PAIR,
            OverworldActivityRules.classifyNearbyCount(1));
        assertEquals(OverworldActivityRules.Activity.POPULATED,
            OverworldActivityRules.classifyNearbyCount(2));
        assertEquals(OverworldActivityRules.Activity.POPULATED,
            OverworldActivityRules.classifyNearbyCount(3));
    }

    @Test
    void nearbyPlayersSuppressIsolatedActivity() {
        assertEquals(0.0, OverworldActivityRules.distanceMultiplier(79.0, 80.0));
    }

    @Test
    void activityIncreasesWithIsolationDistance() {
        assertEquals(0.2, OverworldActivityRules.distanceMultiplier(81.0, 80.0));
        assertEquals(0.5, OverworldActivityRules.distanceMultiplier(160.0, 80.0));
        assertEquals(1.0, OverworldActivityRules.distanceMultiplier(320.0, 80.0));
    }

    @Test
    void invalidDistanceConfigurationFailsClosed() {
        assertEquals(0.0, OverworldActivityRules.distanceMultiplier(200.0, 0.0));
        assertEquals(0.0, OverworldActivityRules.distanceMultiplier(Double.NaN, 80.0));
    }
}
