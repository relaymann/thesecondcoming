package dev.secondcoming.forgotten;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForgottenLandEntityRules implements Listener {
    private final ForgottenLandService dimension;
    private final NamespacedKey holyEntityKey;

    public ForgottenLandEntityRules(JavaPlugin plugin, ForgottenLandService dimension) {
        this.dimension = dimension;
        this.holyEntityKey = new NamespacedKey(plugin, "holy_entity");
    }

    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!dimension.isForgottenLand(event.getLocation().getWorld())) {
            return;
        }
        if (!event.getEntity().getPersistentDataContainer().has(holyEntityKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityPortal(EntityPortalEvent event) {
        if (dimension.isForgottenLand(event.getFrom().getWorld())
            || (event.getTo() != null && dimension.isForgottenLand(event.getTo().getWorld()))) {
            event.setCancelled(true);
        }
    }

    public void markHoly(Entity entity) {
        entity.getPersistentDataContainer().set(holyEntityKey, PersistentDataType.BYTE, (byte) 1);
    }
}
