package dev.secondcoming.influence;

import dev.secondcoming.forgotten.ForgottenLandService;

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
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class InfluenceEngine implements Listener {
    private final SecondComingPlugin plugin;
    private final PlayerProfileStore profiles;
    private final Set<UUID> scheduledTransformations = new HashSet<>();
    private final Map<UUID, Long> lastMeaningfulMovement = new HashMap<>();
    private BukkitTask task;

    public InfluenceEngine(SecondComingPlugin plugin, PlayerProfileStore profiles) {
        this.plugin = plugin;
        this.profiles = profiles;
    }

    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            PlayerProfile profile = profiles.get(player.getUniqueId());
            if (profile.getStage() == InfluenceStage.DEATH) {
                profile.setStage(InfluenceStage.FALLEN_ANGEL);
            }
            lastMeaningfulMovement.put(player.getUniqueId(), System.currentTimeMillis());
            scheduleTransformation(player);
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
        lastMeaningfulMovement.clear();
    }

    private void evaluatePlayers() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getWorld().getName().equals(ForgottenLandService.WORLD_NAME)) {
                continue;
            }
            PlayerProfile profile = profiles.get(player.getUniqueId());
            if (profile.getStage() == InfluenceStage.FALLEN_ANGEL) {
                if (player.getWorld().getEnvironment() == org.bukkit.World.Environment.NORMAL) {
                    double activityMultiplier = activityMultiplier(player);
                    if (player.getGameMode() == GameMode.SURVIVAL && isEligible(player)
                        && hasRecentActivity(player) && activityMultiplier > 0.0) {
                        considerMemoryEcho(player, profile, activityMultiplier);
                        if (plugin.getConfig().getBoolean("progression.enabled", true)) {
                            considerHost(player, profile, activityMultiplier);
                        }
                    }
                }
                continue;
            }

            if (!plugin.getConfig().getBoolean("progression.enabled", true)
                || !isEligible(player) || !hasRecentActivity(player)) {
                continue;
            }

            double activityMultiplier = activityMultiplier(player);
            if (activityMultiplier <= 0.0) {
                continue;
            }
            profile.addExposure(plugin.getConfig().getDouble("progression.evaluation-interval-seconds", 60.0)
                / 60.0 * activityMultiplier);
            updateStage(profile);

            if (profile.getStage() == InfluenceStage.TAKEOVER
                && OverworldActivityRules.classify(player, activityRadius())
                    == OverworldActivityRules.Activity.ISOLATED) {
                scheduleTransformation(player);
            }

            considerAnomaly(player, profile);
        }
    }

    public boolean isEligible(Player player) {
        if (player.getWorld().getName().equals(ForgottenLandService.WORLD_NAME)) {
            return false;
        }
        if (player.getWorld().getEnvironment() != org.bukkit.World.Environment.NORMAL
            || player.getGameMode() != GameMode.SURVIVAL || player.isDead() || player.isSleeping()) {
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
        double minimumDistance = Math.min(64.0, Math.max(0.0,
            plugin.getConfig().getDouble("progression.minimum-distance-from-spawn", 64.0)));
        if (location.distanceSquared(spawn) < minimumDistance * minimumDistance) {
            return false;
        }

        return OverworldActivityRules.classify(player, activityRadius())
            != OverworldActivityRules.Activity.POPULATED;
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
        if (!plugin.getConfig().getBoolean("progression.enabled", true)
            || player.getWorld().getName().equals(ForgottenLandService.WORLD_NAME)) {
            return;
        }
        PlayerProfile profile = profiles.get(player.getUniqueId());
        if (profile.getStage() != InfluenceStage.TAKEOVER
            || !scheduledTransformations.add(player.getUniqueId())) {
            return;
        }

        long delaySeconds = Math.max(1L, plugin.getConfig().getLong("transformation.delay-seconds", 45L));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            UUID playerId = player.getUniqueId();
            scheduledTransformations.remove(playerId);

            if (!player.isOnline() || !isEligible(player)
                || OverworldActivityRules.classify(player, activityRadius())
                    != OverworldActivityRules.Activity.ISOLATED) {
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
        Player player = event.getPlayer();
        PlayerProfile profile = profiles.get(player.getUniqueId());
        if (profile.getStage() == InfluenceStage.DEATH) {
            profile.setStage(InfluenceStage.FALLEN_ANGEL);
        }
        lastMeaningfulMovement.put(player.getUniqueId(), System.currentTimeMillis());
        scheduleTransformation(player);
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        PlayerProfile profile = profiles.get(player.getUniqueId());
        if (profile.getStage() == InfluenceStage.DEATH) {
            profile.setStage(InfluenceStage.FALLEN_ANGEL);
        }
        lastMeaningfulMovement.put(player.getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        if (event.getFrom().getWorld().equals(event.getTo().getWorld())
            && event.getFrom().distanceSquared(event.getTo()) < 0.0025) {
            return;
        }
        lastMeaningfulMovement.put(event.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        lastMeaningfulMovement.remove(event.getPlayer().getUniqueId());
    }

    public boolean hasRecentActivity(Player player) {
        long activityWindow = Math.max(1800L,
            plugin.getConfig().getLong("progression.activity-window-seconds", 1800L)) * 1000L;
        long lastMoved = lastMeaningfulMovement.getOrDefault(player.getUniqueId(), 0L);
        return System.currentTimeMillis() - lastMoved <= activityWindow;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (event.getEntity().getWorld().getName().equals(ForgottenLandService.WORLD_NAME)) {
            return;
        }
        PlayerProfile profile = profiles.get(event.getEntity().getUniqueId());
        if (profile.getStage() != InfluenceStage.TAKEOVER) {
            return;
        }

        profile.setStage(InfluenceStage.DEATH);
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

        if (profile.getStage().ordinal() < minimumStage.ordinal()) {
            return;
        }

        if (!cooldownElapsed(profile, "anomalies.cooldown-minutes", 30L)) {
            return;
        }

        double chance = plugin.getConfig().getDouble("anomalies.chance-per-evaluation", 0.001)
            * spawnChanceMultiplier() * activityMultiplier(player);
        if (chance <= 0.0 || ThreadLocalRandom.current().nextDouble() >= clampChance(chance)) {
            return;
        }

        int flickerChance = profile.getStage().ordinal() >= InfluenceStage.INTRUSION.ordinal() ? 4 : 9;
        if (ThreadLocalRandom.current().nextInt(flickerChance) == 0) {
            playLightFlicker(player, profile.getStage());
        } else {
            playDirectionalAnomaly(player, profile.getStage());
        }
        profile.markAnomaly();
    }

    private void considerMemoryEcho(Player player, PlayerProfile profile, double activityMultiplier) {
        if (!plugin.getConfig().getBoolean("fallen-angels.memory-echoes.enabled", true)
            || !cooldownElapsed(profile, "fallen-angels.memory-echoes.cooldown-minutes", 90L)) {
            return;
        }

        double chance = plugin.getConfig().getDouble("fallen-angels.memory-echoes.chance-per-evaluation", 0.0002)
            * spawnChanceMultiplier() * activityMultiplier;
        if (chance <= 0.0 || ThreadLocalRandom.current().nextDouble() >= clampChance(chance)) {
            return;
        }

        float volume = (float) plugin.getConfig().getDouble("fallen-angels.memory-echoes.volume", 0.18);
        float pitch = (float) plugin.getConfig().getDouble("fallen-angels.memory-echoes.pitch", 0.82);
        String[] echoes = {
            "minecraft:block.amethyst_block.chime",
            "minecraft:block.wooden_door.open",
            "minecraft:block.chest.open",
            "minecraft:block.chain.step",
            "minecraft:block.note_block.bell"
        };
        String echo = echoes[ThreadLocalRandom.current().nextInt(echoes.length)];
        Location origin = player.getLocation();
        double angle = ThreadLocalRandom.current().nextDouble(0.0, Math.PI * 2.0);
        double distance = ThreadLocalRandom.current().nextDouble(4.0, 9.0);
        Location soundLocation = origin.clone().add(
            Math.cos(angle) * distance, ThreadLocalRandom.current().nextDouble(-1.0, 2.0),
            Math.sin(angle) * distance
        );
        if (!soundLocation.getWorld().isChunkLoaded(
            soundLocation.getBlockX() >> 4, soundLocation.getBlockZ() >> 4)) {
            soundLocation = origin;
        }
        player.playSound(soundLocation, echo, SoundCategory.AMBIENT, volume, pitch);
        profile.markAnomaly();
    }

    private void considerHost(Player fallenAngel, PlayerProfile sourceProfile, double activityMultiplier) {
        if (!plugin.getConfig().getBoolean("fallen-angels.host-seeking.enabled", true)) {
            return;
        }

        long cooldownMinutes = Math.max(1L,
            plugin.getConfig().getLong("fallen-angels.host-seeking.cooldown-minutes", 30L));
        if (System.currentTimeMillis() - sourceProfile.getLastHostAttemptAt() < cooldownMinutes * 60_000L) {
            return;
        }

        double chance = clampChance(
            plugin.getConfig().getDouble("fallen-angels.host-seeking.chance-per-evaluation", 0.00025)
                * spawnChanceMultiplier() * activityMultiplier);
        if (chance <= 0.0 || ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }
        sourceProfile.markHostAttempt();

        double radius = Math.max(1.0,
            plugin.getConfig().getDouble("fallen-angels.host-seeking.radius", 5.0));
        double radiusSquared = radius * radius;
        Player host = null;
        double closest = Double.MAX_VALUE;

        for (Player candidate : fallenAngel.getWorld().getPlayers()) {
            if (candidate.equals(fallenAngel)
                || candidate.isDead()
                || candidate.isSleeping()
                || candidate.getGameMode() != GameMode.SURVIVAL
                || !candidate.getWorld().equals(fallenAngel.getWorld())
                || !isEligible(candidate)
                || !hasRecentActivity(candidate)) {
                continue;
            }

            PlayerProfile hostProfile = profiles.get(candidate.getUniqueId());
            if (hostProfile.getStage().ordinal() >= InfluenceStage.TAKEOVER.ordinal()) {
                continue;
            }

            double distance = candidate.getLocation().distanceSquared(fallenAngel.getLocation());
            if (distance <= radiusSquared && distance < closest) {
                closest = distance;
                host = candidate;
            }
        }

        if (host == null) {
            return;
        }

        double exposure = Math.max(0.1,
            plugin.getConfig().getDouble("fallen-angels.host-seeking.exposure-minutes", 1.0));
        profiles.get(host.getUniqueId()).addExposure(exposure);
    }

    private double spawnChanceMultiplier() {
        return clampChance(plugin.getConfig().getDouble("spawn-balance.chance-multiplier", 0.25));
    }

    private double activityRadius() {
        return Math.max(1.0, plugin.getConfig().getDouble("overworld-activity.radius", 80.0));
    }

    private double activityMultiplier(Player player) {
        return OverworldActivityRules.eventChanceMultiplier(player, activityRadius());
    }

    private boolean cooldownElapsed(PlayerProfile profile, String path, long defaultMinutes) {
        long cooldownMillis = Math.max(1L, plugin.getConfig().getLong(path, defaultMinutes)) * 60_000L;
        return System.currentTimeMillis() - profile.getLastAnomalyAt() >= cooldownMillis;
    }

    private double clampChance(double chance) {
        return Math.max(0.0, Math.min(1.0, chance));
    }

    private void playLightFlicker(Player player, InfluenceStage stage) {
        Location origin = player.getLocation();
        int radius = 4;
        java.util.List<Location> candidates = new java.util.ArrayList<>();

        for (int x = -radius; x <= radius; x++) {
            for (int y = -2; y <= 3; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Location candidate = origin.clone().add(x, y, z);
                    if (!origin.getWorld().isChunkLoaded(candidate.getBlockX() >> 4, candidate.getBlockZ() >> 4)) {
                        continue;
                    }
                    org.bukkit.block.Block block = candidate.getBlock();
                    if (block.getLightLevel() > 0
                        && !block.getType().isAir()
                        && !(block.getState() instanceof org.bukkit.block.TileState)) {
                        candidates.add(block.getLocation());
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            playDirectionalAnomaly(player, stage);
            return;
        }

        Location target = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        player.sendBlockChange(target, org.bukkit.Material.AIR.createBlockData());
        long restoreDelay = ThreadLocalRandom.current().nextLong(10L, 31L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()
                || !player.getWorld().equals(target.getWorld())
                || !target.getWorld().isChunkLoaded(target.getBlockX() >> 4, target.getBlockZ() >> 4)) {
                return;
            }
            org.bukkit.block.Block block = target.getBlock();
            player.sendBlockChange(target, block.getBlockData());
        }, restoreDelay);
    }

    private void playDirectionalAnomaly(Player player, InfluenceStage stage) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location origin = player.getLocation();
        double yaw = Math.toRadians(origin.getYaw());
        double distance = random.nextDouble(5.0, 9.0);
        double side = random.nextBoolean() ? 0.0 : random.nextDouble(-2.5, 2.5);
        double x = Math.sin(yaw) * distance + Math.cos(yaw) * side;
        double z = -Math.cos(yaw) * distance + Math.sin(yaw) * side;
        Location soundLocation = origin.clone().add(x, 0.0, z);

        String[] sounds = stage.ordinal() >= InfluenceStage.TAKEOVER.ordinal()
            ? new String[] {
                "minecraft:entity.enderman.stare",
                "minecraft:entity.phantom.ambient",
                "minecraft:entity.player.hurt",
                "minecraft:block.chain.step"
            }
            : stage.ordinal() >= InfluenceStage.INTRUSION.ordinal()
                ? new String[] {
                    "minecraft:block.wooden_door.close",
                    "minecraft:block.chain.step",
                    "minecraft:entity.enderman.stare",
                    "minecraft:entity.phantom.ambient"
                }
                : new String[] {
                    "minecraft:block.wooden_door.close",
                    "minecraft:block.wooden_door.open",
                    "minecraft:block.chain.step"
                };

        float volume = (float) plugin.getConfig().getDouble("anomalies.sound-volume", 0.28);
        float pitch = (float) plugin.getConfig().getDouble("anomalies.sound-pitch", 0.72);
        String sound = sounds[random.nextInt(sounds.length)];
        player.playSound(soundLocation, sound, SoundCategory.AMBIENT, volume, pitch);
    }
}
