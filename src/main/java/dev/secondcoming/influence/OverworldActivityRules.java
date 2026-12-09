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
        java.util.List<Player> group = new java.util.ArrayList<>();
        java.util.Set<java.util.UUID> visited = new java.util.HashSet<>();
        java.util.ArrayDeque<Player> pending = new java.util.ArrayDeque<>();
        pending.add(player);
        visited.add(player.getUniqueId());

        while (!pending.isEmpty()) {
            Player current = pending.removeFirst();
            group.add(current);
            if (group.size() >= 3) {
                return Activity.POPULATED;
            }
            for (Player candidate : current.getWorld().getPlayers()) {
                if (candidate.isDead() || candidate.getGameMode() == GameMode.SPECTATOR
                    || visited.contains(candidate.getUniqueId())) {
                    continue;
                }
                if (candidate.getLocation().distanceSquared(current.getLocation()) <= radius * radius) {
                    visited.add(candidate.getUniqueId());
                    pending.addLast(candidate);
                }
            }
        }

        return group.size() == 2 ? Activity.PAIR : Activity.ISOLATED;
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
