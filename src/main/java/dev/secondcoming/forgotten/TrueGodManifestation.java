package dev.secondcoming.forgotten;

import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class TrueGodManifestation implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;
    private final ForgottenLandDataStore store;
    private final Renderer renderer;
    private final Map<UUID, Sight> active = new HashMap<>();
    private final Map<UUID, Long> lastSightings = new HashMap<>();
    private BukkitTask attemptTask;

    public TrueGodManifestation(JavaPlugin plugin, ForgottenLandService dimension, ForgottenLandDataStore store) {
        this.plugin = plugin;
        this.dimension = dimension;
        this.store = store;
        this.renderer = createRenderer();
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("forgotten-land.true-god.enabled", true)) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        long interval = Math.max(30L,
            plugin.getConfig().getLong("forgotten-land.true-god.check-interval-seconds", 90L));
        long ticks = interval * 20L;
        attemptTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::checkPlayers, ticks, ticks);
    }

    public void stop() {
        if (attemptTask != null) {
            attemptTask.cancel();
            attemptTask = null;
        }
        for (Map.Entry<UUID, Sight> entry : active.entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                renderer.destroy(player, entry.getValue().entityId());
            }
            if (entry.getValue().task() != null) {
                entry.getValue().task().cancel();
            }
        }
        active.clear();
        lastSightings.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        remove(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        remove(event.getEntity());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        hideFallbackSightings(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        hideFallbackSightings(event.getPlayer());
    }

    private void hideFallbackSightings(Player player) {
        renderer.hideFrom(player);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                renderer.hideFrom(player);
            }
        });
    }

    private void checkPlayers() {
        long now = System.currentTimeMillis();
        long cooldown = Math.max(60L,
            plugin.getConfig().getLong("forgotten-land.true-god.cooldown-minutes", 1440L)) * 60_000L;
        double chance = clamp(plugin.getConfig().getDouble(
            "forgotten-land.true-god.chance-per-check", 0.00002)
            * spawnChanceMultiplier());

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!dimension.isForgottenLand(player.getWorld())
                || player.isDead()
                || player.isSleeping()
                || player.getGameMode() != org.bukkit.GameMode.SURVIVAL
                || active.containsKey(player.getUniqueId())) {
                continue;
            }
            if (now - Math.max(lastSightings.getOrDefault(player.getUniqueId(), 0L),
                store.getLastTrueGodSighting(player.getUniqueId())) < cooldown) {
                continue;
            }
            if (ThreadLocalRandom.current().nextDouble() < chance) {
                show(player);
            }
        }
    }

    private void show(Player viewer) {
        World world = viewer.getWorld();
        Location origin = viewer.getLocation();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = random.nextDouble(0.0, Math.PI * 2.0);
        double minimumDistance = Math.max(24.0,
            plugin.getConfig().getDouble("forgotten-land.true-god.minimum-distance", 48.0));
        double maximumDistance = Math.max(minimumDistance + 1.0,
            plugin.getConfig().getDouble("forgotten-land.true-god.maximum-distance", 112.0));
        double distance = random.nextDouble(minimumDistance, maximumDistance);

        int x = (int) Math.floor(origin.getX() + Math.cos(angle) * distance);
        int z = (int) Math.floor(origin.getZ() + Math.sin(angle) * distance);
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return;
        }

        int groundY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        if (groundY <= world.getMinHeight() || groundY + 3 >= world.getMaxHeight()) {
            return;
        }
        Location location = new Location(world, x + 0.5, groundY + 1.0, z + 0.5);
        if (!location.getBlock().isPassable()
            || !location.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
            || !location.clone().add(0.0, 2.0, 0.0).getBlock().isPassable()) {
            return;
        }

        Vector direction = location.toVector().subtract(origin.clone().add(0.0, 1.5, 0.0).toVector());
        double visibleDistance = direction.length();
        if (world.rayTraceBlocks(origin.clone().add(0.0, 1.5, 0.0), direction.normalize(),
            visibleDistance, org.bukkit.FluidCollisionMode.NEVER, true) != null) {
            return;
        }

        float yaw = (float) Math.toDegrees(Math.atan2(
            -(origin.getX() - location.getX()),
            origin.getZ() - location.getZ()
        ));
        int entityId = renderer.spawn(viewer, location, yaw);
        if (entityId < 0) {
            return;
        }

        long sightingTime = System.currentTimeMillis();
        lastSightings.put(viewer.getUniqueId(), sightingTime);
        store.saveTrueGodSighting(viewer.getUniqueId(), sightingTime);
        long duration = Math.max(20L,
            plugin.getConfig().getLong("forgotten-land.true-god.duration-ticks", 50L));
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            private long elapsed;

            @Override
            public void run() {
                if (!viewer.isOnline() || viewer.isDead()
                    || !dimension.isForgottenLand(viewer.getWorld())
                    || viewer.getLocation().distanceSquared(location) < 144.0
                    || elapsed >= duration) {
                    remove(viewer);
                    return;
                }
                Vector lookDirection = viewer.getLocation().toVector().subtract(location.toVector());
                float headYaw = (float) Math.toDegrees(Math.atan2(-lookDirection.getX(), lookDirection.getZ()));
                renderer.lookAt(viewer, entityId, headYaw);
                elapsed += 5L;
            }
        }, 5L, 5L);
        active.put(viewer.getUniqueId(), new Sight(entityId, location, task));
    }

    private void remove(Player player) {
        Sight sight = active.remove(player.getUniqueId());
        if (sight == null) {
            return;
        }
        if (sight.task() != null) {
            sight.task().cancel();
        }
        renderer.destroy(player, sight.entityId());
    }

    private Renderer createRenderer() {
        if (plugin.getServer().getPluginManager().isPluginEnabled("packetevents")) {
            try {
                Class<?> type = Class.forName("dev.secondcoming.forgotten.PacketEventsTrueGodRenderer");
                Constructor<?> constructor = type.getConstructor();
                return (Renderer) constructor.newInstance();
            } catch (ReflectiveOperationException | LinkageError exception) {
                plugin.getLogger().warning("PacketEvents rendering is unavailable; using isolated entity visibility.");
            }
        }
        return new BukkitRenderer(plugin);
    }

    private ItemStack whiteArmor(Material material) {
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.WHITE);
            item.setItemMeta(meta);
        }
        return item;
    }

    private double spawnChanceMultiplier() {
        return clamp(plugin.getConfig().getDouble("spawn-balance.chance-multiplier", 0.25));
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    public interface Renderer {
        int spawn(Player viewer, Location location, float yaw);
        void destroy(Player viewer, int entityId);
        void lookAt(Player viewer, int entityId, float yaw);
        void hideFrom(Player player);
    }

    private record Sight(int entityId, Location location, BukkitTask task) {
    }

    private static final class BukkitRenderer implements Renderer {
        private final JavaPlugin plugin;
        private final Map<Integer, ArmorStand> stands = new HashMap<>();

        private BukkitRenderer(JavaPlugin plugin) {
            this.plugin = plugin;
        }

        @Override
        public int spawn(Player viewer, Location location, float yaw) {
            location.setYaw(yaw);
            ArmorStand stand = location.getWorld().spawn(location, ArmorStand.class, entity -> {
                entity.setVisible(true);
                entity.setInvulnerable(true);
                entity.setSilent(true);
                entity.setGravity(false);
                entity.setPersistent(false);
                entity.setBasePlate(false);
                entity.setArms(true);
                entity.setMarker(false);
                entity.setCollidable(false);
                EntityEquipment equipment = entity.getEquipment();
                if (equipment != null) {
                    equipment.setHelmet(new ItemStack(Material.WHITE_CONCRETE));
                    equipment.setChestplate(armor(Material.LEATHER_CHESTPLATE));
                    equipment.setLeggings(armor(Material.LEATHER_LEGGINGS));
                    equipment.setBoots(armor(Material.LEATHER_BOOTS));
                }
            });
            for (Player other : location.getWorld().getPlayers()) {
                if (!other.equals(viewer)) {
                    other.hideEntity(plugin, stand);
                }
            }
            stands.put(stand.getEntityId(), stand);
            return stand.getEntityId();
        }

        @Override
        public void lookAt(Player viewer, int entityId, float yaw) {
            ArmorStand stand = stands.get(entityId);
            if (stand != null && stand.isValid()) {
                stand.setRotation(yaw, 0.0f);
            }
        }

        @Override
        public void hideFrom(Player player) {
            for (ArmorStand stand : stands.values()) {
                if (stand.isValid() && stand.getWorld().equals(player.getWorld())) {
                    player.hideEntity(plugin, stand);
                }
            }
        }

        @Override
        public void destroy(Player viewer, int entityId) {
            ArmorStand stand = stands.remove(entityId);
            if (stand != null && stand.isValid()) {
                stand.remove();
            }
        }

        private ItemStack armor(Material material) {
            ItemStack item = new ItemStack(material);
            if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
                meta.setColor(Color.WHITE);
                item.setItemMeta(meta);
            }
            return item;
        }
    }
}
