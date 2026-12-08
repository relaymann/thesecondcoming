package dev.secondcoming.forgotten;

import org.bukkit.NamespacedKey;
import org.bukkit.Chunk;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForgottenLandEntityRules implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;
    private final NamespacedKey holyEntityKey;

    public ForgottenLandEntityRules(JavaPlugin plugin, ForgottenLandService dimension) {
        this.plugin = plugin;
        this.dimension = dimension;
        this.holyEntityKey = new NamespacedKey(plugin, "holy_entity");
    }

    public void enforceLoadedChunks() {
        for (Chunk chunk : dimension.world().getLoadedChunks()) {
            removeUnapprovedCreatures(chunk);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (dimension.isForgottenLand(event.getWorld())) {
            removeUnapprovedCreatures(event.getChunk());
        }
    }

    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!dimension.isForgottenLand(event.getLocation().getWorld())) {
            return;
        }
        if (!isHoly(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getEntity() instanceof Creature && !isHoly(event.getEntity())
            && (dimension.isForgottenLand(event.getFrom().getWorld())
            || (event.getTo() != null && dimension.isForgottenLand(event.getTo().getWorld())))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof Creature && !isHoly(event.getEntity())
            && (dimension.isForgottenLand(event.getFrom().getWorld())
            || (event.getTo() != null && dimension.isForgottenLand(event.getTo().getWorld())))) {
            event.setCancelled(true);
        }
    }

    public void markHoly(Entity entity) {
        entity.getPersistentDataContainer().set(holyEntityKey, PersistentDataType.BYTE, (byte) 1);
    }

    private boolean isHoly(Entity entity) {
        return entity.getPersistentDataContainer().has(holyEntityKey, PersistentDataType.BYTE);
    }

    private void removeUnapprovedCreatures(Chunk chunk) {
        for (Entity entity : chunk.getEntities()) {
            if (entity instanceof Creature && !isHoly(entity)) {
                entity.remove();
            }
        }
    }
}
