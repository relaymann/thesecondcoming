package dev.secondcoming.forgotten;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.Location;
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
        world.setSpawnLocation(0, 64, 0);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setKeepSpawnInMemory(true);
    }

    public World world() {
        return world;
    }

    public boolean isForgottenLand(World candidate) {
        return candidate != null && candidate.getName().equals(WORLD_NAME);
    }

    public Location safeArrival() {
        return new Location(world, 0.5, 64.0, 0.5);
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
