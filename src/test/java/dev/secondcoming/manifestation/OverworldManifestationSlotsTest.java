package dev.secondcoming.manifestation;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverworldManifestationSlotsTest {
    @Test
    void limitsActiveTargetsToTwoAcrossManifestationTypes() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();

        try {
            assertTrue(OverworldManifestationSlots.acquire(first));
            assertTrue(OverworldManifestationSlots.acquire(second));
            assertFalse(OverworldManifestationSlots.acquire(third));
            assertEquals(2, OverworldManifestationSlots.activeTargetCount());
        } finally {
            OverworldManifestationSlots.release(first);
            OverworldManifestationSlots.release(second);
            OverworldManifestationSlots.release(third);
        }
    }

    @Test
    void keepsTargetReservedUntilEveryActiveManifestationEnds() {
        UUID target = UUID.randomUUID();

        try {
            assertTrue(OverworldManifestationSlots.acquire(target));
            assertTrue(OverworldManifestationSlots.acquire(target));
            assertEquals(1, OverworldManifestationSlots.activeTargetCount());
            OverworldManifestationSlots.release(target);
            assertEquals(1, OverworldManifestationSlots.activeTargetCount());
            OverworldManifestationSlots.release(target);
            assertEquals(0, OverworldManifestationSlots.activeTargetCount());
        } finally {
            OverworldManifestationSlots.release(target);
            OverworldManifestationSlots.release(target);
        }
    }
}
