package dev.secondcoming.storage;

import dev.secondcoming.SecondComingPlugin;
import dev.secondcoming.influence.InfluenceStage;
import dev.secondcoming.influence.PlayerProfile;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerProfileStore {
    private final SecondComingPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerProfile> profiles = new LinkedHashMap<>();

    public PlayerProfileStore(SecondComingPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public void load() {
        profiles.clear();
        if (!file.exists()) {
            return;
        }

        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = data.getConfigurationSection("players");
        if (players == null) {
            return;
        }

        for (String key : players.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String path = "players." + key;
                double exposure = data.getDouble(path + ".exposure", 0.0);
                String stageName = data.getString(path + ".stage", InfluenceStage.UNTOUCHED.name());
                InfluenceStage stage;
                try {
                    stage = stageName == null ? InfluenceStage.UNTOUCHED : InfluenceStage.valueOf(stageName);
                } catch (IllegalArgumentException exception) {
                    stage = InfluenceStage.UNTOUCHED;
                }

                PlayerProfile profile = new PlayerProfile(
                    exposure,
                    stage,
                    data.getLong(path + ".last-anomaly", 0L),
                    data.getLong(path + ".last-stage-change", System.currentTimeMillis())
                );
                profile.setLastHostAttemptAt(data.getLong(path + ".last-host-attempt", 0L));
                profiles.put(uuid, profile);
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Skipping invalid player profile key: " + key);
            }
        }
    }

    public PlayerProfile get(UUID playerId) {
        return profiles.computeIfAbsent(playerId, id -> new PlayerProfile());
    }

    public void save() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().severe("Could not create plugin data directory.");
            return;
        }

        YamlConfiguration data = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerProfile> entry : profiles.entrySet()) {
            String path = "players." + entry.getKey();
            PlayerProfile profile = entry.getValue();
            data.set(path + ".exposure", profile.getExposure());
            data.set(path + ".stage", profile.getStage().name());
            data.set(path + ".last-anomaly", profile.getLastAnomalyAt());
            data.set(path + ".last-stage-change", profile.getLastStageChangeAt());
            data.set(path + ".last-host-attempt", profile.getLastHostAttemptAt());
        }

        Path temporaryFile = new File(plugin.getDataFolder(), "players.yml.tmp").toPath();
        try {
            data.save(temporaryFile.toFile());
            try {
                Files.move(temporaryFile, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save player profiles: " + exception.getMessage());
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException cleanupException) {
                plugin.getLogger().warning("Could not remove temporary player data file.");
            }
        }
    }
}
