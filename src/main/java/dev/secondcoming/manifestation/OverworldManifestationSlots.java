package dev.secondcoming.manifestation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class OverworldManifestationSlots {
    private static final int MAXIMUM_TARGETS = 2;
    private static final Map<UUID, Integer> ACTIVE_TARGETS = new HashMap<>();

    private OverworldManifestationSlots() {
    }

    static boolean acquire(UUID playerId) {
        if (ACTIVE_TARGETS.containsKey(playerId)) {
            ACTIVE_TARGETS.merge(playerId, 1, Integer::sum);
            return true;
        }
        if (ACTIVE_TARGETS.size() >= MAXIMUM_TARGETS) {
            return false;
        }
        ACTIVE_TARGETS.put(playerId, 1);
        return true;
    }

    static void release(UUID playerId) {
        Integer count = ACTIVE_TARGETS.get(playerId);
        if (count == null) {
            return;
        }
        if (count <= 1) {
            ACTIVE_TARGETS.remove(playerId);
        } else {
            ACTIVE_TARGETS.put(playerId, count - 1);
        }
    }

    static int activeTargetCount() {
        return ACTIVE_TARGETS.size();
    }
}
