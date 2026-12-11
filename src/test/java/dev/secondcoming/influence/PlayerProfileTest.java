package dev.secondcoming.influence;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerProfileTest {
    @Test
    void startsWithoutInfluence() {
        PlayerProfile profile = new PlayerProfile();

        assertEquals(InfluenceStage.UNTOUCHED, profile.getStage());
        assertEquals(0.0, profile.getExposure(), 0.000001);
    }

    @Test
    void onlyAcceptsPositiveFiniteExposure() {
        PlayerProfile profile = new PlayerProfile();

        profile.addExposure(4.5);
        profile.addExposure(-2.0);
        profile.addExposure(Double.NaN);
        profile.addExposure(Double.POSITIVE_INFINITY);

        assertEquals(4.5, profile.getExposure(), 0.000001);
    }

    @Test
    void exposureAdditionCannotOverflowToInfinity() {
        PlayerProfile profile = new PlayerProfile(Double.MAX_VALUE, InfluenceStage.UNTOUCHED, 0L, 0L);

        profile.addExposure(1.0);

        assertTrue(Double.isFinite(profile.getExposure()));
        assertEquals(Double.MAX_VALUE, profile.getExposure());
    }

    @Test
    void invalidPersistedExposureFallsBackToZero() {
        PlayerProfile profile = new PlayerProfile(Double.NaN, InfluenceStage.CONTACT, 0L, 0L);

        assertEquals(0.0, profile.getExposure(), 0.000001);
    }

    @Test
    void stageProgressionCannotMoveBackwards() {
        PlayerProfile profile = new PlayerProfile();

        profile.setStage(InfluenceStage.TAKEOVER);
        profile.setStage(InfluenceStage.DEATH);
        profile.setStage(InfluenceStage.INFLUENCE);
        profile.setStage(InfluenceStage.CONTACT);

        assertEquals(InfluenceStage.DEATH, profile.getStage());

        profile.setStage(InfluenceStage.FALLEN_ANGEL);

        assertEquals(InfluenceStage.FALLEN_ANGEL, profile.getStage());
    }

    @Test
    void stageChangesUpdateTheirTimestamp() {
        PlayerProfile profile = new PlayerProfile();
        long before = System.currentTimeMillis();

        profile.setStage(InfluenceStage.CONTACT);

        assertTrue(profile.getLastStageChangeAt() >= before);
    }

    @Test
    void hostAttemptCooldownCanBeRestored() {
        PlayerProfile profile = new PlayerProfile();
        long timestamp = 1_800_000_000_000L;

        profile.setLastHostAttemptAt(timestamp);

        assertEquals(timestamp, profile.getLastHostAttemptAt());
    }

    @Test
    void markingHostAttemptUpdatesItsTimestamp() {
        PlayerProfile profile = new PlayerProfile();
        long before = System.currentTimeMillis();

        profile.markHostAttempt();

        assertTrue(profile.getLastHostAttemptAt() >= before);
    }
}
