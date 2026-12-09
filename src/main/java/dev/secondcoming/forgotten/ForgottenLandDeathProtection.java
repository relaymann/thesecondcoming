package dev.secondcoming.forgotten;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForgottenLandDeathProtection implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandDataStore store;
    private final String worldName;

    public ForgottenLandDeathProtection(JavaPlugin plugin, ForgottenLandDataStore store, String worldName) {
        this.plugin = plugin;
        this.store = store;
        this.worldName = worldName;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!player.getWorld().getName().equals(worldName)) {
            return;
        }

        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.setDroppedExp(0);
        event.getDrops().clear();
        try {
            store.saveDeath(player);
        } catch (RuntimeException exception) {
            plugin.getLogger().severe("Could not persist a Forgotten Land death snapshot: " + exception.getMessage());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        restoreNextTick(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        restoreNextTick(event.getPlayer());
    }

    private void restoreNextTick(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                store.restoreDeath(player);
            }
        });
    }
}
