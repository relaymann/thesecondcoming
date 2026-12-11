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
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class StalkingManifestation implements Listener {
    private enum Form {
        ANGEL,
        DISGUISED_DEMON,
        TRUE_DEMON
    }

    private final SecondComingPlugin plugin;
    private final PlayerProfileStore profiles;
    private final InfluenceEngine influenceEngine;
    private final NamespacedKey lastStalkingKey;
    private final Map<UUID, StalkingEncounter> encounters = new HashMap<>();
    private BukkitTask attemptTask;

    public StalkingManifestation(SecondComingPlugin plugin, PlayerProfileStore profiles, InfluenceEngine influenceEngine) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.influenceEngine = influenceEngine;
        this.lastStalkingKey = new NamespacedKey(plugin, "last_stalking_encounter");
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("manifestations.stalking.enabled", true)) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        long interval = Math.max(20L,
            plugin.getConfig().getLong("manifestations.stalking.check-interval-seconds", 90L));
        attemptTask = plugin.getServer().getScheduler().runTaskTimer(
            plugin, this::checkPlayers, interval * 20L, interval * 20L);
    }

    public void stop() {
        if (attemptTask != null) {
            attemptTask.cancel();
            attemptTask = null;
        }
        for (StalkingEncounter encounter : new ArrayList<>(encounters.values())) {
            encounter.stop();
        }
        encounters.clear();
    }

    private void checkPlayers() {
        long now = System.currentTimeMillis();
        long cooldown = Math.max(60L,
            plugin.getConfig().getLong("manifestations.stalking.cooldown-minutes", 480L)) * 60_000L;
        double baseChance = clamp(plugin.getConfig().getDouble(
            "manifestations.stalking.chance-per-check", 0.00015)
            * 40.0 * plugin.getConfig().getDouble("manifestations.stalking.rate-scale", 16.0)
            * spawnChanceMultiplier());

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (OverworldManifestationSlots.activeTargetCount() >= 2
                || encounters.containsKey(player.getUniqueId()) || !eligible(player)) {
                continue;
            }
            long last = player.getPersistentDataContainer().getOrDefault(
                lastStalkingKey, PersistentDataType.LONG, 0L);
            if (now - last < cooldown) {
                continue;
            }
            double chance = baseChance
                * OverworldActivityRules.eventChanceMultiplier(player, activityRadius());
            if (chance > 0.0 && ThreadLocalRandom.current().nextDouble() < chance) {
                begin(player);
            }
        }
    }

    private boolean eligible(Player player) {
        if (!player.isOnline() || !influenceEngine.isEligible(player)
            || !influenceEngine.hasRecentActivity(player)
            || OverworldActivityRules.classify(player, activityRadius())
                != OverworldActivityRules.Activity.ISOLATED) {
            return false;
        }
        InfluenceStage stage = profiles.get(player.getUniqueId()).getStage();
        if (stage.ordinal() < InfluenceStage.CONTACT.ordinal()
            || stage == InfluenceStage.FALLEN_ANGEL) {
            return false;
        }
        return true;
    }

    private void begin(Player viewer) {
        if (!eligible(viewer)) {
            return;
        }
        Location location = findInitialLocation(viewer);
        if (location == null) {
            return;
        }
        Form form = chooseForm();
        ArmorStand figure = location.getWorld().spawn(location, ArmorStand.class, stand -> {
            stand.setVisible(true);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setGravity(false);
            stand.setPersistent(false);
            stand.setBasePlate(false);
            stand.setArms(true);
            stand.setMarker(true);
            stand.setCollidable(false);
            equip(stand, form);
        });
        if (!OverworldManifestationSlots.acquire(viewer.getUniqueId())) {
            figure.remove();
            return;
        }
        for (Player other : location.getWorld().getPlayers()) {
            if (!other.equals(viewer)) {
                other.hideEntity(plugin, figure);
            }
        }
        viewer.getPersistentDataContainer().set(
            lastStalkingKey, PersistentDataType.LONG, System.currentTimeMillis());
        profiles.get(viewer.getUniqueId()).markAnomaly();
        StalkingEncounter encounter = new StalkingEncounter(viewer, figure, form);
        encounters.put(viewer.getUniqueId(), encounter);
        encounter.task = plugin.getServer().getScheduler().runTaskTimer(plugin, encounter, 10L, 10L);
    }

    private Form chooseForm() {
        double roll = ThreadLocalRandom.current().nextDouble();
        if (roll < 0.42) {
            return Form.ANGEL;
        }
        if (roll < 0.78) {
            return Form.DISGUISED_DEMON;
        }
        return Form.TRUE_DEMON;
    }

    private Location findInitialLocation(Player viewer) {
        Location origin = viewer.getLocation();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        World world = viewer.getWorld();
        for (int attempt = 0; attempt < 8; attempt++) {
            double distance = random.nextDouble(22.0, 34.0);
            double yaw = Math.toRadians(origin.getYaw() + random.nextDouble(145.0, 215.0));
            int x = (int) Math.floor(origin.getX() - Math.sin(yaw) * distance);
            int z = (int) Math.floor(origin.getZ() + Math.cos(yaw) * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            boolean underground = origin.getBlockY() <= plugin.getConfig().getInt("progression.underground-y", 48)
                && origin.getBlock().getLightLevel() <= plugin.getConfig().getInt("progression.maximum-underground-light", 2);
            Location location = underground
                ? findGroundedLocation(world, x, z, origin.getBlockY())
                : findGroundedLocation(world, x, z, world.getHighestBlockYAt(x, z) + 1);
            if (location == null) {
                continue;
            }
            location.setDirection(origin.toVector().subtract(location.toVector()));
            if (viewer.hasLineOfSight(location)) {
                return location;
            }
        }
        return null;
    }

    private Location findGroundedLocation(World world, int x, int z, int aroundY) {
        for (int offset = 0; offset <= 5; offset++) {
            int[] candidates = offset == 0 ? new int[]{aroundY} : new int[]{aroundY + offset, aroundY - offset};
            for (int y : candidates) {
                if (y <= world.getMinHeight() || y + 3 >= world.getMaxHeight()) {
                    continue;
                }
                Location candidate = new Location(world, x + 0.5, y, z + 0.5);
                if (clear(candidate)
                    && candidate.clone().subtract(0.0, 1.0, 0.0).getBlock().getType().isSolid()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private boolean clear(Location location) {
        return location.getBlock().isPassable()
            && location.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
            && location.clone().add(0.0, 2.0, 0.0).getBlock().isPassable();
    }

    private void equip(ArmorStand stand, Form form) {
        EntityEquipment equipment = stand.getEquipment();
        if (equipment == null) {
            return;
        }
        Color color = switch (form) {
            case ANGEL -> Color.fromRGB(238, 238, 230);
            case DISGUISED_DEMON -> Color.fromRGB(222, 220, 211);
            case TRUE_DEMON -> Color.fromRGB(190, 10, 20);
        };
        ItemStack helmet = new ItemStack(Material.WHITE_CONCRETE);
        if (helmet.getItemMeta() != null) {
            var meta = helmet.getItemMeta();
            String model = switch (form) {
                case ANGEL -> "angel_head";
                case DISGUISED_DEMON -> "disguised_demon_head";
                case TRUE_DEMON -> "true_demon_head";
            };
            meta.setItemModel(new NamespacedKey("secondcoming", model));
            helmet.setItemMeta(meta);
        }
        equipment.setHelmet(helmet);
        equipment.setChestplate(leather(Material.LEATHER_CHESTPLATE, color));
        equipment.setLeggings(leather(Material.LEATHER_LEGGINGS, color));
        equipment.setBoots(leather(Material.LEATHER_BOOTS, color));
    }

    private ItemStack leather(Material material, Color color) {
        ItemStack item = new ItemStack(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        if (meta != null) {
            meta.setColor(color);
            item.setItemMeta(meta);
        }
        return item;
    }

    private double spawnChanceMultiplier() {
        return clamp(plugin.getConfig().getDouble("spawn-balance.chance-multiplier", 0.25));
    }

    private double activityRadius() {
        return Math.max(1.0, plugin.getConfig().getDouble("overworld-activity.radius", 80.0));
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        hideFrom(player);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                hideFrom(player);
            }
        });
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        hideFrom(event.getPlayer());
        StalkingEncounter encounter = encounters.remove(event.getPlayer().getUniqueId());
        if (encounter != null) {
            encounter.stop();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        StalkingEncounter encounter = encounters.remove(event.getPlayer().getUniqueId());
        if (encounter != null) {
            encounter.stop();
        }
    }

    private void hideFrom(Player player) {
        for (Map.Entry<UUID, StalkingEncounter> entry : encounters.entrySet()) {
            if (!entry.getKey().equals(player.getUniqueId())
                && entry.getValue().figure.isValid()
                && entry.getValue().figure.getWorld().equals(player.getWorld())) {
                player.hideEntity(plugin, entry.getValue().figure);
            }
        }
    }

    private final class StalkingEncounter implements Runnable {
        private final Player viewer;
        private final ArmorStand figure;
        private final Form form;
        private final long expiresAt;
        private BukkitTask task;
        private int ticks;

        private StalkingEncounter(Player viewer, ArmorStand figure, Form form) {
            this.viewer = viewer;
            this.figure = figure;
            this.form = form;
            this.expiresAt = System.currentTimeMillis()
                + ThreadLocalRandom.current().nextLong(25_000L, 51_000L);
        }

        @Override
        public void run() {
            if (!viewer.isOnline() || viewer.isDead() || !figure.isValid()
                || viewer.getWorld() != figure.getWorld()
                || System.currentTimeMillis() >= expiresAt
                || !eligible(viewer)) {
                stop();
                return;
            }
            Location eye = viewer.getEyeLocation();
            Vector toFigure = figure.getLocation().toVector().subtract(eye.toVector());
            double distance = toFigure.length();
            if (distance < 9.0 || distance > 52.0) {
                stop();
                return;
            }
            if (viewer.getEyeLocation().getDirection().normalize().dot(toFigure.normalize()) > 0.965
                && viewer.hasLineOfSight(figure)) {
                stop();
                return;
            }

            for (Player other : figure.getWorld().getPlayers()) {
                if (!other.equals(viewer)) {
                    other.hideEntity(plugin, figure);
                }
            }
            ticks += 10;
            if (ticks >= 50) {
                ticks = 0;
                repositionBehindViewer();
            }
            if (form == Form.TRUE_DEMON
                || (form == Form.DISGUISED_DEMON && ThreadLocalRandom.current().nextInt(4) == 0)) {
                Location eyes = figure.getLocation().add(0.0, 1.68, 0.0);
                double yaw = Math.toRadians(figure.getLocation().getYaw());
                double frontX = -Math.sin(yaw) * 0.14;
                double frontZ = Math.cos(yaw) * 0.14;
                double sideX = Math.cos(yaw) * 0.105;
                double sideZ = Math.sin(yaw) * 0.105;
                Particle.DustOptions black = new Particle.DustOptions(Color.BLACK, 0.22f);
                viewer.spawnParticle(Particle.DUST, eyes.clone().add(frontX - sideX, 0.0, frontZ - sideZ),
                    1, 0.0, 0.0, 0.0, 0.0, black);
                viewer.spawnParticle(Particle.DUST, eyes.clone().add(frontX + sideX, 0.0, frontZ + sideZ),
                    1, 0.0, 0.0, 0.0, 0.0, black);
            } else if (form == Form.ANGEL && ticks == 10) {
                viewer.playSound(figure.getLocation(), "minecraft:block.amethyst_block.chime",
                    SoundCategory.AMBIENT, 0.08f, 0.55f);
            }
        }

        private void repositionBehindViewer() {
            Location origin = viewer.getLocation();
            ThreadLocalRandom random = ThreadLocalRandom.current();
            double yaw = Math.toRadians(origin.getYaw() + random.nextDouble(145.0, 215.0));
            double distance = random.nextDouble(24.0, 38.0);
            int x = (int) Math.floor(origin.getX() - Math.sin(yaw) * distance);
            int z = (int) Math.floor(origin.getZ() + Math.cos(yaw) * distance);
            World world = viewer.getWorld();
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                return;
            }
            Location viewerLocation = viewer.getLocation();
            boolean underground = viewerLocation.getBlockY() <= plugin.getConfig().getInt("progression.underground-y", 48)
                && viewerLocation.getBlock().getLightLevel() <= plugin.getConfig().getInt("progression.maximum-underground-light", 2);
            Location next = underground
                ? findGroundedLocation(world, x, z, viewerLocation.getBlockY())
                : findGroundedLocation(world, x, z, world.getHighestBlockYAt(x, z) + 1);
            if (next == null || viewer.getLocation().distanceSquared(next) < 225.0) {
                return;
            }
            next.setDirection(viewer.getLocation().toVector().subtract(next.toVector()));
            figure.teleport(next);
        }

        private void stop() {
            if (task != null) {
                task.cancel();
                task = null;
            }
            if (figure.isValid()) {
                figure.remove();
            }
            OverworldManifestationSlots.release(viewer.getUniqueId());
            encounters.remove(viewer.getUniqueId(), this);
        }
    }
}
