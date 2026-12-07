package dev.secondcoming.influence;

import dev.secondcoming.SecondComingPlugin;
import dev.secondcoming.storage.PlayerProfileStore;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class InfluenceEngine implements Listener {
    private final SecondComingPlugin plugin;
    private final PlayerProfileStore profiles;
    private final Set<UUID> scheduledTransformations = new HashSet<>();
    private BukkitTask task;

    public InfluenceEngine(SecondComingPlugin plugin, PlayerProfileStore profiles) {
        this.plugin = plugin;
        this.profiles = profiles;
    }

    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            scheduleTransformation(player);
        }

        if (!plugin.getConfig().getBoolean("progression.enabled", true)) {
            return;
        }

        long intervalSeconds = Math.max(10L, plugin.getConfig().getLong("progression.evaluation-interval-seconds", 60L));
        long intervalTicks = intervalSeconds * 20L;
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::evaluatePlayers, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        scheduledTransformations.clear();
    }

    private void evaluatePlayers() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!isEligible(player)) {
                continue;
            }

            PlayerProfile profile = profiles.get(player.getUniqueId());
            InfluenceStage previousStage = profile.getStage();
            profile.addExposure(plugin.getConfig().getDouble("progression.evaluation-interval-seconds", 60.0) / 60.0);
            updateStage(profile);

            if (previousStage.ordinal() < InfluenceStage.TAKEOVER.ordinal()
                && profile.getStage() == InfluenceStage.TAKEOVER) {
                scheduleTransformation(player);
            }

            considerAnomaly(player, profile);
        }
    }

    private boolean isEligible(Player player) {
        if (player.getGameMode() != GameMode.SURVIVAL || player.isDead() || player.isSleeping()) {
            return false;
        }

        Location location = player.getLocation();
        long time = player.getWorld().getTime();
        boolean nighttime = time >= 13000L && time <= 23000L;
        int undergroundY = plugin.getConfig().getInt("progression.underground-y", 48);
        int maximumLight = plugin.getConfig().getInt("progression.maximum-underground-light", 2);
        boolean undergroundDarkness = location.getBlockY() <= undergroundY
            && location.getBlock().getLightLevel() <= maximumLight;

        if (!nighttime && !undergroundDarkness) {
            return false;
        }

        Location spawn = player.getWorld().getSpawnLocation();
        double minimumDistance = plugin.getConfig().getDouble("progression.minimum-distance-from-spawn", 128.0);
        if (location.distanceSquared(spawn) < minimumDistance * minimumDistance) {
            return false;
        }

        double isolationRadius = plugin.getConfig().getDouble("progression.isolation-radius", 48.0);
        double isolationRadiusSquared = isolationRadius * isolationRadius;
        for (Player nearby : player.getWorld().getPlayers()) {
            if (nearby.equals(player) || nearby.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (nearby.getLocation().distanceSquared(location) <= isolationRadiusSquared) {
                return false;
            }
        }
        return true;
    }

    private void updateStage(PlayerProfile profile) {
        double exposure = profile.getExposure();
        InfluenceStage next = InfluenceStage.UNTOUCHED;

        if (exposure >= plugin.getConfig().getDouble("progression.exposure.takeover", 720.0)) {
            next = InfluenceStage.TAKEOVER;
        } else if (exposure >= plugin.getConfig().getDouble("progression.exposure.intrusion", 300.0)) {
            next = InfluenceStage.INTRUSION;
        } else if (exposure >= plugin.getConfig().getDouble("progression.exposure.influence", 90.0)) {
            next = InfluenceStage.INFLUENCE;
        } else if (exposure >= plugin.getConfig().getDouble("progression.exposure.contact", 20.0)) {
            next = InfluenceStage.CONTACT;
        }

        profile.setStage(next);
    }

    private void scheduleTransformation(Player player) {
        PlayerProfile profile = profiles.get(player.getUniqueId());
        if (profile.getStage() != InfluenceStage.TAKEOVER
            || !scheduledTransformations.add(player.getUniqueId())) {
            return;
        }

        long delaySeconds = Math.max(1L, plugin.getConfig().getLong("transformation.delay-seconds", 45L));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            UUID playerId = player.getUniqueId();
            scheduledTransformations.remove(playerId);

            if (!player.isOnline() || player.isDead()) {
                return;
            }

            PlayerProfile currentProfile = profiles.get(playerId);
            if (currentProfile.getStage() == InfluenceStage.TAKEOVER) {
                player.setHealth(0.0);
            }
        }, delaySeconds * 20L);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        scheduleTransformation(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        PlayerProfile profile = profiles.get(event.getEntity().getUniqueId());
        if (profile.getStage() != InfluenceStage.TAKEOVER) {
            return;
        }

        profile.setStage(InfluenceStage.FALLEN_ANGEL);
        event.setKeepInventory(false);
        event.setKeepLevel(false);
    }

    private void considerAnomaly(Player player, PlayerProfile profile) {
        if (!plugin.getConfig().getBoolean("anomalies.enabled", true)) {
            return;
        }

        InfluenceStage minimumStage;
        try {
            String configuredStage = plugin.getConfig().getString("anomalies.minimum-stage", "INFLUENCE");
            minimumStage = configuredStage == null ? InfluenceStage.INFLUENCE : InfluenceStage.valueOf(configuredStage);
        } catch (IllegalArgumentException exception) {
            minimumStage = InfluenceStage.INFLUENCE;
        }

        if (profile.getStage().ordinal() < minimumStage.ordinal()
            || profile.getStage() == InfluenceStage.FALLEN_ANGEL) {
            return;
        }

        long cooldownMillis = Math.max(1L, plugin.getConfig().getLong("anomalies.cooldown-minutes", 30L)) * 60_000L;
        long now = System.currentTimeMillis();
        if (now - profile.getLastAnomalyAt() < cooldownMillis) {
            return;
        }

        double chance = plugin.getConfig().getDouble("anomalies.chance-per-evaluation", 0.016);
        if (ThreadLocalRandom.current().nextDouble() >= Math.max(0.0, Math.min(1.0, chance))) {
            return;
        }

        float volume = (float) plugin.getConfig().getDouble("anomalies.sound-volume", 0.35);
        float pitch = (float) plugin.getConfig().getDouble("anomalies.sound-pitch", 0.65);
        player.playSound(player.getLocation(), "minecraft:ambient.cave", SoundCategory.AMBIENT, volume, pitch);
        profile.markAnomaly();
    }
}
