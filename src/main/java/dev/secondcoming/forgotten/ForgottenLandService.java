package dev.secondcoming.forgotten;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.TileState;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForgottenLandService {
    public static final String WORLD_NAME = "secondcoming_forgotten_land";

    private final JavaPlugin plugin;
    private World world;

    public ForgottenLandService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        WorldCreator creator = new WorldCreator(WORLD_NAME)
            .environment(World.Environment.NORMAL)
            .type(WorldType.NORMAL)
            .generator(new ForgottenLandChunkGenerator())
            .biomeProvider(new ForgottenLandBiomeProvider());

        world = Bukkit.getWorld(WORLD_NAME);
        if (world == null) {
            world = creator.createWorld();
        }
        if (world == null) {
            throw new IllegalStateException("Could not create The Forgotten Land world.");
        }

        world.setDifficulty(Difficulty.NORMAL);
        world.setSpawnLocation(0, 65, 0);
        createReturnGateway();
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setKeepSpawnInMemory(true);
    }

    private void createReturnGateway() {
        if (plugin.getConfig().getBoolean("forgotten-land.return-gateway-created", false)) {
            return;
        }
        int x = 0;
        int z = 0;
        int floorY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        if (!hasNaturalGatewayArea(x, floorY, z)) {
            return;
        }
        Material[] stone = {
            Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS,
            Material.CRACKED_STONE_BRICKS, Material.MOSSY_COBBLESTONE
        };
        for (int offset = -2; offset <= 2; offset++) {
            world.getBlockAt(x + offset, floorY, z - 2).setType(stone[Math.floorMod(offset + 2, stone.length)], false);
            world.getBlockAt(x + offset, floorY, z + 2).setType(stone[Math.floorMod(offset + 3, stone.length)], false);
        }
        for (int height = 1; height <= 4; height++) {
            world.getBlockAt(x - 2, floorY + height, z).setType(Material.MOSSY_STONE_BRICKS, false);
            world.getBlockAt(x + 2, floorY + height, z).setType(Material.STONE_BRICKS, false);
        }
        for (int offset = -2; offset <= 2; offset++) {
            world.getBlockAt(x + offset, floorY + 5, z).setType(Material.STONE_BRICKS, false);
        }
        world.getBlockAt(x, floorY + 1, z).setType(Material.BELL, false);
        if (world.getBlockAt(x, floorY + 1, z).getState() instanceof TileState tile) {
            tile.getPersistentDataContainer().set(
                new NamespacedKey(plugin, "gateway_kind"),
                PersistentDataType.STRING,
                "entrance_return"
            );
            tile.update(true, false);
        }
        plugin.getConfig().set("forgotten-land.return-gateway-created", true);
        plugin.saveConfig();
    }

    private boolean hasNaturalGatewayArea(int x, int floorY, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (world.getBlockAt(x + dx, floorY, z + dz).getType() != Material.GRASS_BLOCK) {
                    return false;
                }
                for (int dy = 1; dy <= 5; dy++) {
                    if (!world.getBlockAt(x + dx, floorY + dy, z + dz).getType().isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public World world() {
        return world;
    }

    public boolean isForgottenLand(World candidate) {
        return candidate != null && candidate.getName().equals(WORLD_NAME);
    }

    public Location safeArrival() {
        return new Location(world, 0.5, 65.0, 0.5);
    }

    public void enter(org.bukkit.entity.Player player) {
        if (world != null) {
            player.teleport(safeArrival());
        }
    }

    public void returnToOverworld(org.bukkit.entity.Player player, Location gateway) {
        World destinationWorld = gateway.getWorld();
        if (destinationWorld != null && destinationWorld.getEnvironment() == World.Environment.NORMAL
            && !isForgottenLand(destinationWorld)) {
            player.teleport(gateway);
        } else {
            World overworld = Bukkit.getWorlds().stream()
                .filter(candidate -> candidate.getEnvironment() == World.Environment.NORMAL && !isForgottenLand(candidate))
                .findFirst()
                .orElse(Bukkit.getWorlds().getFirst());
            player.teleport(overworld.getSpawnLocation());
        }
    }
}
