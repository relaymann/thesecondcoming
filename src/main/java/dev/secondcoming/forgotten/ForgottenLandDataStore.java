package dev.secondcoming.forgotten;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

public final class ForgottenLandDataStore {
    private final File databaseFile;
    private final Logger logger;
    private Connection connection;

    public ForgottenLandDataStore(File databaseFile, Logger logger) {
        this.databaseFile = databaseFile;
        this.logger = logger;
    }

    public synchronized void load() throws SQLException, ClassNotFoundException {
        Class.forName("dev.secondcoming.internal.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("""
                CREATE TABLE IF NOT EXISTS forgotten_deaths (
                    player_uuid TEXT PRIMARY KEY NOT NULL,
                    payload TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                )
                """);
            statement.execute("""
                CREATE TABLE IF NOT EXISTS forgotten_true_god_sightings (
                    player_uuid TEXT PRIMARY KEY NOT NULL,
                    last_seen INTEGER NOT NULL
                )
                """);
            statement.execute("""
                CREATE TABLE IF NOT EXISTS forgotten_locations (
                    location_key TEXT PRIMARY KEY NOT NULL,
                    world_name TEXT NOT NULL,
                    x INTEGER NOT NULL,
                    y INTEGER NOT NULL,
                    z INTEGER NOT NULL,
                    yaw REAL NOT NULL,
                    pitch REAL NOT NULL
                )
                """);
        }
    }

    public synchronized void saveDeath(Player player) {
        if (connection == null) {
            throw new IllegalStateException("Forgotten Land storage is not initialized.");
        }

        PlayerInventory inventory = player.getInventory();
        YamlConfiguration snapshot = new YamlConfiguration();
        snapshot.set("contents", inventory.getContents());
        snapshot.set("armor", inventory.getArmorContents());
        snapshot.set("extra", inventory.getExtraContents());
        snapshot.set("level", player.getLevel());
        snapshot.set("experience", player.getExp());
        snapshot.set("total-experience", player.getTotalExperience());
        snapshot.set("food", player.getFoodLevel());
        snapshot.set("saturation", player.getSaturation());
        snapshot.set("cursor", player.getOpenInventory().getCursor());

        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO forgotten_deaths (player_uuid, payload, created_at)
            VALUES (?, ?, ?)
            ON CONFLICT(player_uuid) DO UPDATE SET
                payload = excluded.payload,
                created_at = excluded.created_at
            """)) {
            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, snapshot.saveToString());
            statement.setLong(3, System.currentTimeMillis());
            statement.executeUpdate();
        } catch (SQLException exception) {
            logger.severe("Could not protect a Forgotten Land death: " + exception.getMessage());
            throw new IllegalStateException("Could not persist Forgotten Land death protection.", exception);
        }
    }

    public synchronized boolean restoreDeath(Player player) {
        if (connection == null) {
            return false;
        }

        String payload;
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT payload FROM forgotten_deaths WHERE player_uuid = ?")) {
            statement.setString(1, player.getUniqueId().toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return false;
                }
                payload = result.getString("payload");
            }
        } catch (SQLException exception) {
            logger.severe("Could not read a protected Forgotten Land inventory: " + exception.getMessage());
            return false;
        }

        YamlConfiguration snapshot = new YamlConfiguration();
        try {
            snapshot.loadFromString(payload);
            PlayerInventory inventory = player.getInventory();
            inventory.clear();
            inventory.setArmorContents(readItems(snapshot.getList("armor")));
            inventory.setExtraContents(readItems(snapshot.getList("extra")));
            inventory.setContents(readItems(snapshot.getList("contents")));
            player.setLevel(snapshot.getInt("level"));
            player.setExp((float) snapshot.getDouble("experience"));
            player.setTotalExperience(snapshot.getInt("total-experience"));
            player.setFoodLevel(snapshot.getInt("food", 20));
            player.setSaturation((float) snapshot.getDouble("saturation", 5.0));
            player.getOpenInventory().setCursor(snapshot.getItemStack("cursor"));
            player.saveData();

            try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM forgotten_deaths WHERE player_uuid = ?")) {
                delete.setString(1, player.getUniqueId().toString());
                delete.executeUpdate();
            }
            return true;
        } catch (Exception exception) {
            logger.severe("Could not restore a protected Forgotten Land inventory: " + exception.getMessage());
            return false;
        }
    }

    private ItemStack[] readItems(List<?> values) {
        if (values == null) {
            return new ItemStack[0];
        }
        ItemStack[] items = new ItemStack[values.size()];
        for (int index = 0; index < values.size(); index++) {
            Object value = values.get(index);
            items[index] = value instanceof ItemStack item ? item : null;
        }
        return items;
    }

    public synchronized void saveLocation(String key, String worldName, int x, int y, int z, float yaw, float pitch) {
        if (connection == null) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO forgotten_locations (location_key, world_name, x, y, z, yaw, pitch)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(location_key) DO UPDATE SET
                world_name = excluded.world_name,
                x = excluded.x,
                y = excluded.y,
                z = excluded.z,
                yaw = excluded.yaw,
                pitch = excluded.pitch
            """)) {
            statement.setString(1, key);
            statement.setString(2, worldName);
            statement.setInt(3, x);
            statement.setInt(4, y);
            statement.setInt(5, z);
            statement.setFloat(6, yaw);
            statement.setFloat(7, pitch);
            statement.executeUpdate();
        } catch (SQLException exception) {
            logger.severe("Could not save a Forgotten Land gateway location: " + exception.getMessage());
        }
    }

    public synchronized GatewayLocation getLocation(String key) {
        if (connection == null) {
            return null;
        }
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT world_name, x, y, z, yaw, pitch
            FROM forgotten_locations WHERE location_key = ?
            """)) {
            statement.setString(1, key);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new GatewayLocation(
                    result.getString("world_name"),
                    result.getInt("x"),
                    result.getInt("y"),
                    result.getInt("z"),
                    result.getFloat("yaw"),
                    result.getFloat("pitch")
                );
            }
        } catch (SQLException exception) {
            logger.severe("Could not load a Forgotten Land gateway location: " + exception.getMessage());
            return null;
        }
    }

    public synchronized long getLastTrueGodSighting(UUID playerId) {
        if (connection == null) {
            return 0L;
        }
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT last_seen FROM forgotten_true_god_sightings WHERE player_uuid = ?")) {
            statement.setString(1, playerId.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("last_seen") : 0L;
            }
        } catch (SQLException exception) {
            logger.severe("Could not read a true-God sighting record: " + exception.getMessage());
            return System.currentTimeMillis();
        }
    }

    public synchronized void saveTrueGodSighting(UUID playerId, long timestamp) {
        if (connection == null) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO forgotten_true_god_sightings (player_uuid, last_seen)
            VALUES (?, ?)
            ON CONFLICT(player_uuid) DO UPDATE SET last_seen = excluded.last_seen
            """)) {
            statement.setString(1, playerId.toString());
            statement.setLong(2, timestamp);
            statement.executeUpdate();
        } catch (SQLException exception) {
            logger.severe("Could not save a true-God sighting record: " + exception.getMessage());
        }
    }

    public synchronized void close() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException exception) {
            logger.warning("Could not close Forgotten Land storage cleanly.");
        } finally {
            connection = null;
        }
    }

    public record GatewayLocation(String worldName, int x, int y, int z, float yaw, float pitch) {
    }
}
