package dev.secondcoming.discovery;

import dev.secondcoming.forgotten.ForgottenLandService;
import dev.secondcoming.forgotten.ForgottenLandGenerationProtection;
import dev.secondcoming.influence.OverworldActivityRules;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class DiscoveryGenerator implements Listener {
    private static final Set<Material> NATURAL_GROUND = Set.of(
        Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
        Material.PODZOL, Material.MOSS_BLOCK, Material.SAND, Material.RED_SAND
    );

    private final JavaPlugin plugin;
    private final ForgottenLandGenerationProtection protection;

    public DiscoveryGenerator(JavaPlugin plugin, ForgottenLandGenerationProtection protection) {
        this.plugin = plugin;
        this.protection = protection;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk() || event.getWorld().getName().equals(ForgottenLandService.WORLD_NAME)
            || !plugin.getConfig().getBoolean("discoveries.structures.enabled", true)) {
            return;
        }

        Chunk chunk = event.getChunk();
        if (!isCandidate(chunk)) {
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> generateIfSuitable(chunk));
    }

    private boolean isCandidate(Chunk chunk) {
        World world = chunk.getWorld();
        long seed = world.getSeed();
        long mixed = seed
            ^ ((long) chunk.getX() * 341873128712L)
            ^ ((long) chunk.getZ() * 132897987541L);
        Random random = new Random(mixed);
        int denominator = Math.max(1, plugin.getConfig().getInt("discoveries.structures.chunks-per-structure", 2200));
        return random.nextInt(denominator) == 0;
    }

    private void generateIfSuitable(Chunk chunk) {
        World world = chunk.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL
            || !world.isChunkLoaded(chunk.getX(), chunk.getZ())) {
            return;
        }

        int x = (chunk.getX() << 4) + 8;
        int z = (chunk.getZ() << 4) + 8;
        Player nearestPlayer = null;
        double nearestDistanceSquared = Double.MAX_VALUE;
        for (Player candidate : world.getPlayers()) {
            if (candidate.isDead() || candidate.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
                continue;
            }
            Location playerLocation = candidate.getLocation();
            double dx = playerLocation.getX() - x;
            double dz = playerLocation.getZ() - z;
            double distanceSquared = dx * dx + dz * dz;
            if (distanceSquared < nearestDistanceSquared) {
                nearestDistanceSquared = distanceSquared;
                nearestPlayer = candidate;
            }
        }
        if (nearestPlayer == null) {
            return;
        }
        double activityRadius = Math.max(1.0, plugin.getConfig().getDouble("overworld-activity.radius", 80.0));
        double activityMultiplier = OverworldActivityRules.eventChanceMultiplier(nearestPlayer, activityRadius);
        if (activityMultiplier <= 0.0 || ThreadLocalRandom.current().nextDouble() >= activityMultiplier) {
            return;
        }

        int minimumDistance = Math.max(0, plugin.getConfig().getInt("discoveries.structures.minimum-distance-from-spawn", 384));
        Location spawn = world.getSpawnLocation();
        if (spawn.distanceSquared(new Location(world, x, spawn.getY(), z)) < (double) minimumDistance * minimumDistance) {
            return;
        }

        String biome = world.getBiome(x, world.getHighestBlockYAt(x, z), z).getKey().getKey().toLowerCase(Locale.ROOT);
        List<String> allowed = plugin.getConfig().getStringList("discoveries.structures.allowed-biomes");
        if (!allowed.isEmpty() && !allowed.contains(biome)) {
            return;
        }

        int surfaceY = world.getHighestBlockYAt(x, z);
        int baseY = surfaceY + 1;
        if (baseY <= world.getMinHeight() + 2 || baseY >= world.getMaxHeight() - 8) {
            return;
        }

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                int cornerY = world.getHighestBlockYAt(x + dx, z + dz);
                minY = Math.min(minY, cornerY);
                maxY = Math.max(maxY, cornerY);
                Material ground = world.getBlockAt(x + dx, cornerY, z + dz).getType();
                if (!NATURAL_GROUND.contains(ground)) {
                    return;
                }
            }
        }

        if (maxY - minY > 2 || !isAreaClear(world, x, baseY, z)
            || !protection.claim(world, x - 3, x + 3, z - 3, z + 3)) {
            return;
        }

        long seed = world.getSeed() ^ ((long) chunk.getX() << 32) ^ chunk.getZ();
        Random random = new Random(seed);
        buildRuin(world, x, baseY, z, random);
    }

    private boolean isAreaClear(World world, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                Block ground = world.getBlockAt(x + dx, y - 1, z + dz);
                if (!NATURAL_GROUND.contains(ground.getType())) {
                    return false;
                }
                for (int dy = 0; dy <= 4; dy++) {
                    Block block = world.getBlockAt(x + dx, y + dy, z + dz);
                    if (!block.isPassable()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void buildRuin(World world, int x, int y, int z, Random random) {
        int variant = random.nextInt(3);
        if (variant == 0) {
            buildEnclosure(world, x, y, z, random);
        } else if (variant == 1) {
            buildBrokenArch(world, x, y, z, random);
        } else {
            buildFoundation(world, x, y, z, random);
        }

    }

    private void buildEnclosure(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS};
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if ((Math.abs(dx) == 3 || Math.abs(dz) == 3) && random.nextDouble() >= 0.18) {
                    world.getBlockAt(x + dx, y, z + dz).setType(stone[random.nextInt(stone.length)], false);
                }
            }
        }
        world.getBlockAt(x, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
        world.getBlockAt(x, y + 1, z).setType(Material.POLISHED_BLACKSTONE, false);
        placeBrokenPillars(world, x, y, z);
    }

    private void buildBrokenArch(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS};
        for (int offset = -2; offset <= 2; offset++) {
            world.getBlockAt(x + offset, y, z - 2).setType(stone[random.nextInt(stone.length)], false);
            world.getBlockAt(x + offset, y, z + 2).setType(stone[random.nextInt(stone.length)], false);
        }
        for (int height = 0; height < 3; height++) {
            world.getBlockAt(x - 2, y + height, z).setType(Material.STONE_BRICKS, false);
            if (height < 2 || random.nextBoolean()) {
                world.getBlockAt(x + 2, y + height, z).setType(Material.MOSSY_STONE_BRICKS, false);
            }
        }
        world.getBlockAt(x - 2, y + 3, z).setType(Material.STONE_BRICK_STAIRS, false);
        world.getBlockAt(x - 1, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
        placeBrokenPillars(world, x, y, z);
    }

    private void buildFoundation(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.STONE_BRICKS};
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (random.nextDouble() < 0.48) {
                    world.getBlockAt(x + dx, y, z + dz).setType(stone[random.nextInt(stone.length)], false);
                }
            }
        }
        for (int height = 0; height < 2; height++) {
            world.getBlockAt(x - 3, y + height, z - 2).setType(Material.MOSSY_STONE_BRICKS, false);
            world.getBlockAt(x - 3, y + height, z - 1).setType(Material.STONE_BRICKS, false);
            if (random.nextBoolean()) {
                world.getBlockAt(x + 3, y + height, z + 2).setType(Material.CRACKED_STONE_BRICKS, false);
            }
        }
        world.getBlockAt(x, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
    }

    private void placeBrokenPillars(World world, int x, int y, int z) {
        world.getBlockAt(x - 2, y, z - 2).setType(Material.STONE_BRICK_WALL, false);
        world.getBlockAt(x + 2, y, z + 2).setType(Material.STONE_BRICK_WALL, false);
        world.getBlockAt(x - 2, y, z + 2).setType(Material.STONE_BRICK_WALL, false);
        world.getBlockAt(x + 2, y, z - 2).setType(Material.STONE_BRICK_WALL, false);
    }

}
