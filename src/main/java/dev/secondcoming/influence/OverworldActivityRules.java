package dev.secondcoming.influence;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;

public final class OverworldActivityRules {
    public enum Activity {
        ISOLATED,
        PAIR,
        POPULATED
    }

    private OverworldActivityRules() {
    }

    public static Activity classify(Player player, double radius) {
        int nearbyPlayers = 0;
        double radiusSquared = radius * radius;
        for (Player other : player.getWorld().getPlayers()) {
            if (other.equals(player) || other.isDead() || other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (other.getLocation().distanceSquared(player.getLocation()) <= radiusSquared
                && ++nearbyPlayers >= 2) {
                return Activity.POPULATED;
            }
        }
        return classifyNearbyCount(nearbyPlayers);
    }

    static Activity classifyNearbyCount(int nearbyPlayers) {
        if (nearbyPlayers >= 2) {
            return Activity.POPULATED;
        }
        return nearbyPlayers == 1 ? Activity.PAIR : Activity.ISOLATED;
    }

    public static double isolationMultiplier(Player player, double radius) {
        double nearestDistanceSquared = Double.MAX_VALUE;
        for (Player other : player.getWorld().getPlayers()) {
            if (other.equals(player) || other.isDead() || other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            nearestDistanceSquared = Math.min(nearestDistanceSquared,
                other.getLocation().distanceSquared(player.getLocation()));
        }

        if (nearestDistanceSquared == Double.MAX_VALUE) {
            return 1.0;
        }

        return distanceMultiplier(Math.sqrt(nearestDistanceSquared), radius);
    }

    static double distanceMultiplier(double nearestDistance, double radius) {
        if (!Double.isFinite(nearestDistance) || !Double.isFinite(radius) || radius <= 0.0) {
            return 0.0;
        }
        if (nearestDistance < radius) {
            return 0.0;
        }
        if (nearestDistance < radius * 2.0) {
            return 0.2;
        }
        if (nearestDistance < radius * 4.0) {
            return 0.5;
        }
        return 1.0;
    }

    public static double eventChanceMultiplier(Player player, double radius) {
        Activity activity = classify(player, radius);
        return switch (activity) {
            case ISOLATED -> isolationMultiplier(player, radius);
            case PAIR -> 0.015;
            case POPULATED -> 0.0;
        };
    }
}
