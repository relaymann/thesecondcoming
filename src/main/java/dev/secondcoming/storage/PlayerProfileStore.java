package dev.secondcoming.storage;

import dev.secondcoming.SecondComingPlugin;
import dev.secondcoming.influence.InfluenceStage;
import dev.secondcoming.influence.PlayerProfile;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerProfileStore {
    private static final String DRIVER = "dev.secondcoming.internal.sqlite.JDBC";
    private final SecondComingPlugin plugin;
    private final File databaseFile;
    private final File legacyFile;
    private final Map<UUID, PlayerProfile> profiles = new LinkedHashMap<>();
    private Connection connection;

    public PlayerProfileStore(SecondComingPlugin plugin) {
        this.plugin = plugin;
        this.databaseFile = new File(plugin.getDataFolder(), "secondcoming.db");
        this.legacyFile = new File(plugin.getDataFolder(), "players.yml");
    }

    public synchronized void load() {
        profiles.clear();
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            throw new IllegalStateException("Could not create plugin data directory.");
        }

        try {
            Class.forName(DRIVER);
            connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
                statement.execute("PRAGMA journal_mode = WAL");
                statement.execute("PRAGMA synchronous = NORMAL");
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS profiles (
                        uuid TEXT PRIMARY KEY NOT NULL,
                        exposure REAL NOT NULL,
                        stage TEXT NOT NULL,
                        last_anomaly INTEGER NOT NULL,
                        last_stage_change INTEGER NOT NULL,
                        last_host_attempt INTEGER NOT NULL
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS metadata (
                        key TEXT PRIMARY KEY NOT NULL,
                        value TEXT NOT NULL
                    )
                    """);
            }
            migrateLegacyProfiles();
            loadProfiles();
        } catch (ClassNotFoundException | SQLException exception) {
            closeConnection();
            throw new IllegalStateException("Could not initialize SQLite profile storage.", exception);
        }
    }

    public synchronized PlayerProfile get(UUID playerId) {
        return profiles.computeIfAbsent(playerId, id -> new PlayerProfile());
    }

    public synchronized void save() {
        if (connection == null || profiles.isEmpty()) {
            return;
        }

        String sql = """
            INSERT INTO profiles (uuid, exposure, stage, last_anomaly, last_stage_change, last_host_attempt)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                exposure = excluded.exposure,
                stage = excluded.stage,
                last_anomaly = excluded.last_anomaly,
                last_stage_change = excluded.last_stage_change,
                last_host_attempt = excluded.last_host_attempt
            """;

        try {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (Map.Entry<UUID, PlayerProfile> entry : profiles.entrySet()) {
                    PlayerProfile profile = entry.getValue();
                    statement.setString(1, entry.getKey().toString());
                    statement.setDouble(2, profile.getExposure());
                    statement.setString(3, profile.getStage().name());
                    statement.setLong(4, profile.getLastAnomalyAt());
                    statement.setLong(5, profile.getLastStageChangeAt());
                    statement.setLong(6, profile.getLastHostAttemptAt());
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            connection.commit();
        } catch (SQLException exception) {
            rollback();
            plugin.getLogger().severe("Could not save player profiles: " + exception.getMessage());
        } finally {
            restoreAutoCommit();
        }
    }

    public synchronized void close() {
        closeConnection();
    }

    private void migrateLegacyProfiles() throws SQLException {
        if (Boolean.parseBoolean(getMetadata("legacy_yaml_migrated"))) {
            return;
        }

        connection.setAutoCommit(false);
        try {
            if (legacyFile.isFile()) {
                YamlConfiguration data = new YamlConfiguration();
                try {
                    data.load(legacyFile);
                } catch (IOException | InvalidConfigurationException exception) {
                    throw new SQLException("Could not read legacy player profiles.", exception);
                }
                ConfigurationSection players = data.getConfigurationSection("players");
                if (players != null) {
                    String sql = """
                        INSERT OR IGNORE INTO profiles
                        (uuid, exposure, stage, last_anomaly, last_stage_change, last_host_attempt)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """;
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        for (String key : players.getKeys(false)) {
                            UUID uuid;
                            try {
                                uuid = UUID.fromString(key);
                            } catch (IllegalArgumentException exception) {
                                plugin.getLogger().warning("Skipping invalid player profile key: " + key);
                                continue;
                            }

                            String path = "players." + key;
                            double exposure = data.getDouble(path + ".exposure", 0.0);
                            if (!Double.isFinite(exposure) || exposure < 0.0) {
                                exposure = 0.0;
                            }
                            statement.setString(1, uuid.toString());
                            statement.setDouble(2, exposure);
                            statement.setString(3, parseStage(data.getString(
                                path + ".stage", InfluenceStage.UNTOUCHED.name())).name());
                            statement.setLong(4, Math.max(0L, data.getLong(path + ".last-anomaly", 0L)));
                            statement.setLong(5, Math.max(0L, data.getLong(
                                path + ".last-stage-change", System.currentTimeMillis())));
                            statement.setLong(6, Math.max(0L, data.getLong(path + ".last-host-attempt", 0L)));
                            statement.addBatch();
                        }
                        statement.executeBatch();
                    }
                }
            }
            setMetadata("legacy_yaml_migrated", "true");
            connection.commit();
        } catch (RuntimeException | SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void loadProfiles() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("""
                 SELECT uuid, exposure, stage, last_anomaly, last_stage_change, last_host_attempt
                 FROM profiles
                 """)) {
            while (results.next()) {
                try {
                    UUID uuid = UUID.fromString(results.getString("uuid"));
                    PlayerProfile profile = new PlayerProfile(
                        results.getDouble("exposure"),
                        parseStage(results.getString("stage")),
                        results.getLong("last_anomaly"),
                        results.getLong("last_stage_change")
                    );
                    profile.setLastHostAttemptAt(results.getLong("last_host_attempt"));
                    profiles.put(uuid, profile);
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Skipping invalid UUID in SQLite profile storage.");
                }
            }
        }
    }

    private InfluenceStage parseStage(String name) {
        if (name == null) {
            return InfluenceStage.UNTOUCHED;
        }
        try {
            return InfluenceStage.valueOf(name);
        } catch (IllegalArgumentException exception) {
            return InfluenceStage.UNTOUCHED;
        }
    }

    private String getMetadata(String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT value FROM metadata WHERE key = ?")) {
            statement.setString(1, key);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString("value") : null;
            }
        }
    }

    private void setMetadata(String key, String value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO metadata (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value")) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.executeUpdate();
        }
    }

    private void rollback() {
        try {
            connection.rollback();
        } catch (SQLException exception) {
            plugin.getLogger().severe("Could not roll back player profile storage: " + exception.getMessage());
        }
    }

    private void restoreAutoCommit() {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException exception) {
            plugin.getLogger().severe("Could not restore SQLite transaction state: " + exception.getMessage());
        }
    }

    private void closeConnection() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException exception) {
            plugin.getLogger().warning("Could not close SQLite profile storage cleanly.");
        } finally {
            connection = null;
        }
    }
}
