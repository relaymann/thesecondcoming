package dev.secondcoming.manifestation;

import dev.secondcoming.SecondComingPlugin;
import dev.secondcoming.influence.InfluenceStage;
import dev.secondcoming.influence.OverworldActivityRules;
import dev.secondcoming.influence.InfluenceEngine;
import dev.secondcoming.storage.PlayerProfileStore;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class FalseGodManifestation implements Listener {
    private final SecondComingPlugin plugin;
    private final PlayerProfileStore profiles;
    private final InfluenceEngine influenceEngine;
    private final NamespacedKey lastAppearanceKey;
    private final Map<UUID, Long> lastAppearances = new HashMap<>();
    private final Map<UUID, ArmorStand> apparitions = new HashMap<>();
    private final Map<UUID, BukkitTask> particleTasks = new HashMap<>();
    private BukkitTask attemptTask;

    public FalseGodManifestation(SecondComingPlugin plugin, PlayerProfileStore profiles, InfluenceEngine influenceEngine) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.influenceEngine = influenceEngine;
        this.lastAppearanceKey = new NamespacedKey(plugin, "false_god_last_appearance");
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("manifestations.false-god.enabled", true)) {
            return;
        }
        long interval = Math.min(90L, Math.max(20L,
            plugin.getConfig().getLong("manifestations.false-god.check-interval-seconds", 90L)));
        long ticks = interval * 20L;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        attemptTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::checkPlayers, ticks, ticks);
    }

    public void stop() {
        if (attemptTask != null) {
            attemptTask.cancel();
            attemptTask = null;
        }
        for (BukkitTask task : particleTasks.values()) {
            task.cancel();
        }
        particleTasks.clear();
        for (UUID id : apparitions.keySet()) {
            OverworldManifestationSlots.release(id);
        }
        for (ArmorStand stand : apparitions.values()) {
            if (stand.isValid()) {
                stand.remove();
            }
        }
        apparitions.clear();
        lastAppearances.clear();
    }

    private void checkPlayers() {
        long now = System.currentTimeMillis();
        long cooldown = Math.min(720L, Math.max(60L,
            plugin.getConfig().getLong("manifestations.false-god.cooldown-minutes", 720L))) * 60_000L;
        double chance = clamp(plugin.getConfig().getDouble(
            "manifestations.false-god.chance-per-check", 0.00005)
            * 20.0 * plugin.getConfig().getDouble("manifestations.false-god.rate-scale", 30.0)
            * spawnChanceMultiplier());

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (apparitions.size() >= 2 || OverworldManifestationSlots.activeTargetCount() >= 2) {
                break;
            }
            if (!isEligible(player) || apparitions.containsKey(player.getUniqueId())
                || OverworldActivityRules.classify(player, activityRadius())
                    != OverworldActivityRules.Activity.ISOLATED) {
                continue;
            }
            long lastAppearance = Math.max(
                lastAppearances.getOrDefault(player.getUniqueId(), 0L),
                player.getPersistentDataContainer().getOrDefault(lastAppearanceKey, PersistentDataType.LONG, 0L)
            );
            if (now - lastAppearance < cooldown) {
                continue;
            }
            double distanceMultiplier = OverworldActivityRules.isolationMultiplier(player, activityRadius());
            if (ThreadLocalRandom.current().nextDouble() < chance * distanceMultiplier) {
                show(player);
            }
        }
    }

    private double spawnChanceMultiplier() {
        return clamp(plugin.getConfig().getDouble("spawn-balance.chance-multiplier", 0.25));
    }

    private double activityRadius() {
        return Math.max(1.0, plugin.getConfig().getDouble("overworld-activity.radius", 80.0));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        hideExistingFor(event.getPlayer());
    }

    @EventHandler
    public void onPlayerWorldChange(PlayerChangedWorldEvent event) {
        hideExistingFor(event.getPlayer());
    }

    private void hideExistingFor(Player player) {
        hideExistingNow(player);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                hideExistingNow(player);
            }
        });
    }

    private void hideExistingNow(Player player) {
        for (Map.Entry<UUID, ArmorStand> entry : apparitions.entrySet()) {
            ArmorStand stand = entry.getValue();
            if (!entry.getKey().equals(player.getUniqueId()) && stand.isValid()
                && stand.getWorld().equals(player.getWorld())) {
                player.hideEntity(plugin, stand);
            }
        }
    }

    private boolean isEligible(Player player) {
        if (!player.isOnline() || !influenceEngine.isEligible(player)
            || !influenceEngine.hasRecentActivity(player)
            || OverworldActivityRules.classify(player, activityRadius())
                != OverworldActivityRules.Activity.ISOLATED) {
            return false;
        }

        InfluenceStage stage = profiles.get(player.getUniqueId()).getStage();
        if (stage.ordinal() < InfluenceStage.INFLUENCE.ordinal()
            || stage == InfluenceStage.FALLEN_ANGEL) {
            return false;
        }

        return true;
    }

    private void show(Player viewer) {
        World world = viewer.getWorld();
        Location origin = viewer.getLocation();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double yaw = Math.toRadians(origin.getYaw() + random.nextDouble(-18.0, 18.0));
        double minimumDistance = Math.max(8.0,
            plugin.getConfig().getDouble("manifestations.false-god.minimum-distance", 72.0));
        double maximumDistance = Math.max(minimumDistance + 1.0,
            plugin.getConfig().getDouble("manifestations.false-god.maximum-distance", 96.0));
        double distance = random.nextDouble(minimumDistance, maximumDistance);

        int x = (int) Math.floor(origin.getX() - Math.sin(yaw) * distance);
        int z = (int) Math.floor(origin.getZ() + Math.cos(yaw) * distance);
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return;
        }

        int playerY = origin.getBlockY();
        int undergroundY = plugin.getConfig().getInt("progression.underground-y", 48);
        int maximumLight = plugin.getConfig().getInt("progression.maximum-underground-light", 2);
        boolean underground = playerY <= undergroundY && origin.getBlock().getLightLevel() <= maximumLight;
        Location location = underground
            ? findUndergroundLocation(world, x, z, playerY)
            : findSurfaceLocation(world, x, z);
        if (location == null) {
            return;
        }

        location.setDirection(origin.toVector().subtract(location.toVector()));
        ArmorStand stand = world.spawn(location, ArmorStand.class, entity -> {
            entity.setVisible(true);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setGravity(false);
            entity.setPersistent(false);
            entity.setBasePlate(false);
            entity.setArms(true);
            entity.setMarker(true);
            entity.setCollidable(false);
            EntityEquipment equipment = entity.getEquipment();
            if (equipment != null) {
                ItemStack helmet = new ItemStack(Material.WHITE_CONCRETE);
                if (helmet.getItemMeta() != null) {
                    var meta = helmet.getItemMeta();
                    meta.setItemModel(new NamespacedKey("secondcoming", "false_god_head"));
                    helmet.setItemMeta(meta);
                }
                equipment.setHelmet(helmet);
                equipment.setChestplate(whiteArmor(Material.LEATHER_CHESTPLATE));
                equipment.setLeggings(whiteArmor(Material.LEATHER_LEGGINGS));
                equipment.setBoots(whiteArmor(Material.LEATHER_BOOTS));
            }
        });

        if (!viewer.hasLineOfSight(stand)) {
            stand.remove();
            return;
        }

        for (Player other : world.getPlayers()) {
            if (!other.equals(viewer)) {
                other.hideEntity(plugin, stand);
            }
        }

        UUID id = viewer.getUniqueId();
        if (!OverworldManifestationSlots.acquire(id)) {
            stand.remove();
            return;
        }
        apparitions.put(id, stand);
        long appearanceTime = System.currentTimeMillis();
        lastAppearances.put(id, appearanceTime);
        viewer.getPersistentDataContainer().set(lastAppearanceKey, PersistentDataType.LONG, appearanceTime);
        profiles.get(id).markAnomaly();

        int lifetime = (int) Math.max(20L,
            plugin.getConfig().getLong("manifestations.false-god.duration-ticks", 60L));
        BukkitTask particleTask = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            private int elapsed;

            @Override
            public void run() {
                if (!viewer.isOnline() || !stand.isValid() || !isEligible(viewer)
                    || viewer.getWorld() != world
                    || viewer.getLocation().distanceSquared(location) < 900.0
                    || elapsed >= lifetime) {
                    remove(id);
                    return;
                }

                for (Player other : world.getPlayers()) {
                    if (!other.equals(viewer)) {
                        other.hideEntity(plugin, stand);
                    }
                }
                Location head = stand.getLocation().add(0.0, 1.72, 0.0);
                double facing = Math.toRadians(stand.getLocation().getYaw());
                double forwardX = -Math.sin(facing) * 0.19;
                double forwardZ = Math.cos(facing) * 0.19;
                Particle.DustOptions eyes = new Particle.DustOptions(
                    Color.fromRGB(48, 8, 12), 0.22f);
                viewer.spawnParticle(Particle.DUST,
                    head.clone().add(forwardX - 0.105, 0.0, forwardZ), 1, 0.0, 0.0, 0.0, 0.0, eyes);
                viewer.spawnParticle(Particle.DUST,
                    head.clone().add(forwardX + 0.105, 0.0, forwardZ), 1, 0.0, 0.0, 0.0, 0.0, eyes);
                elapsed += 2;
            }
        }, 0L, 2L);
        particleTasks.put(id, particleTask);
    }

    private Location findSurfaceLocation(World world, int x, int z) {
        int groundY = world.getHighestBlockYAt(x, z);
        if (groundY <= world.getMinHeight() || groundY + 3 >= world.getMaxHeight()) {
            return null;
        }
        Location location = new Location(world, x + 0.5, groundY + 1.0, z + 0.5);
        return hasClearance(location) ? location : null;
    }

    private Location findUndergroundLocation(World world, int x, int z, int aroundY) {
        for (int offset = 0; offset <= 8; offset++) {
            int[] candidates = offset == 0
                ? new int[]{aroundY}
                : new int[]{aroundY + offset, aroundY - offset};
            for (int y : candidates) {
                if (y <= world.getMinHeight() || y + 3 >= world.getMaxHeight()) {
                    continue;
                }
                Location candidate = new Location(world, x + 0.5, y, z + 0.5);
                if (hasClearance(candidate)
                    && candidate.clone().subtract(0.0, 1.0, 0.0).getBlock().getType().isSolid()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private boolean hasClearance(Location location) {
        return location.getBlock().isPassable()
            && location.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
            && location.clone().add(0.0, 2.0, 0.0).getBlock().isPassable();
    }

    private ItemStack whiteArmor(Material material) {
        ItemStack item = new ItemStack(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        if (meta != null) {
            meta.setColor(Color.WHITE);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void remove(UUID id) {
        BukkitTask task = particleTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        ArmorStand stand = apparitions.remove(id);
        if (stand != null) {
            OverworldManifestationSlots.release(id);
        }
        if (stand != null && stand.isValid()) {
            stand.remove();
        }
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
