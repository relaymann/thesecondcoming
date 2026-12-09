package dev.secondcoming.forgotten;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Bell;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;
import java.util.Random;

public final class ForgottenLandGatewayGenerator implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;
    private final ForgottenLandDataStore store;
    private final ForgottenLandGenerationProtection protection;

    public ForgottenLandGatewayGenerator(JavaPlugin plugin, ForgottenLandService dimension, ForgottenLandDataStore store, ForgottenLandGenerationProtection protection) {
        this.plugin = plugin;
        this.dimension = dimension;
        this.store = store;
        this.protection = protection;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk()) {
            return;
        }
        World world = event.getWorld();
        if (dimension.isForgottenLand(world)) {
            generateExitGateway(event);
            return;
        }
        World primaryOverworld = plugin.getServer().getWorlds().stream()
            .filter(candidate -> candidate.getEnvironment() == World.Environment.NORMAL
                && !dimension.isForgottenLand(candidate))
            .findFirst()
            .orElse(null);
        if (world.getEnvironment() == World.Environment.NORMAL && world.equals(primaryOverworld)) {
            generateEntranceGateway(event);
        }
    }

    private void generateEntranceGateway(ChunkLoadEvent event) {
        if (!plugin.getConfig().getBoolean("forgotten-land.gateways.entrance.enabled", true)) {
            return;
        }
        World world = event.getWorld();
        int centerX = (event.getChunk().getX() << 4) + 8;
        int centerZ = (event.getChunk().getZ() << 4) + 8;
        Location spawn = world.getSpawnLocation();
        long dx = (long) centerX - spawn.getBlockX();
        long dz = (long) centerZ - spawn.getBlockZ();
        int minimumDistance = Math.max(5000,
            plugin.getConfig().getInt("forgotten-land.gateways.entrance.minimum-distance-from-spawn", 5000));
        if (dx * dx + dz * dz < (long) minimumDistance * minimumDistance) {
            return;
        }

        int denominator = Math.max(1,
            plugin.getConfig().getInt("forgotten-land.gateways.entrance.chunks-per-gateway", 100000));
        Random random = new Random(mix(world.getSeed(), event.getChunk().getX(), event.getChunk().getZ(), 0x5F3759DF));
        if (random.nextInt(denominator) != 0) {
            return;
        }

        int y = world.getHighestBlockYAt(centerX, centerZ, HeightMap.MOTION_BLOCKING) + 1;
        if (!isClearNaturalArea(world, centerX, y, centerZ, 5, 7)
            || !protection.claim(world, centerX - 5, centerX + 5, centerZ - 5, centerZ + 5)) {
            return;
        }
        buildGateway(world, centerX, y, centerZ, "entrance");
        store.saveLocation("entrance", world.getName(), centerX, y + 1, centerZ, 0.0f, 0.0f);
    }

    private void generateExitGateway(ChunkLoadEvent event) {
        if (!plugin.getConfig().getBoolean("forgotten-land.gateways.exits.enabled", true)) {
            return;
        }
        World world = event.getWorld();
        int centerX = (event.getChunk().getX() << 4) + 8;
        int centerZ = (event.getChunk().getZ() << 4) + 8;
        int denominator = Math.max(1,
            plugin.getConfig().getInt("forgotten-land.gateways.exits.chunks-per-gateway", 18000));
        Random random = new Random(mix(world.getSeed(), event.getChunk().getX(), event.getChunk().getZ(), 0x1B873593));
        if (random.nextInt(denominator) != 0) {
            return;
        }
        int y = world.getHighestBlockYAt(centerX, centerZ, HeightMap.MOTION_BLOCKING) + 1;
        if (!isClearNaturalArea(world, centerX, y, centerZ, 5, 7)
            || !protection.claim(world, centerX - 5, centerX + 5, centerZ - 5, centerZ + 5)) {
            return;
        }
        buildGateway(world, centerX, y, centerZ, "exit");
    }

    private boolean isClearNaturalArea(World world, int x, int y, int z, int radius, int height) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                Material ground = world.getBlockAt(x + dx, y - 1, z + dz).getType();
                if (ground != Material.GRASS_BLOCK && ground != Material.DIRT && ground != Material.STONE) {
                    return false;
                }
                for (int dy = 0; dy < height; dy++) {
                    Material existing = world.getBlockAt(x + dx, y + dy, z + dz).getType();
                    if (existing != Material.AIR && existing != Material.LIGHT) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void buildGateway(World world, int x, int y, int z, String kind) {
        Material[] weathered = {
            Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS,
            Material.CRACKED_STONE_BRICKS, Material.MOSSY_COBBLESTONE
        };
        Random random = new Random(mix(world.getSeed(), x, z, kind.hashCode()));
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    world.getBlockAt(x + dx, y - 1, z + dz)
                        .setType(weathered[random.nextInt(weathered.length)], false);
                }
            }
        }

        for (int height = 0; height <= 4; height++) {
            Material left = height == 4 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS;
            Material right = height == 4 ? Material.CRACKED_STONE_BRICKS : Material.MOSSY_STONE_BRICKS;
            world.getBlockAt(x - 2, y + height, z).setType(left, false);
            world.getBlockAt(x + 2, y + height, z).setType(right, false);
        }
        for (int dx = -2; dx <= 2; dx++) {
            world.getBlockAt(x + dx, y + 4, z).setType(weathered[random.nextInt(weathered.length)], false);
        }
        world.getBlockAt(x - 2, y + 5, z).setType(Material.MOSSY_STONE_BRICK_WALL, false);
        world.getBlockAt(x + 2, y + 5, z).setType(Material.CRACKED_STONE_BRICKS, false);

        Block marker = world.getBlockAt(x, y, z);
        marker.setType(Material.BELL, false);
        if (marker.getState() instanceof TileState tile) {
            tile.getPersistentDataContainer().set(
                new org.bukkit.NamespacedKey(plugin, "gateway_kind"),
                PersistentDataType.STRING,
                kind
            );
            tile.update(true, false);
        }
    }

    private long mix(long seed, int x, int z, int salt) {
        long value = seed ^ ((long) x * 341873128712L) ^ ((long) z * 132897987541L) ^ salt;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
