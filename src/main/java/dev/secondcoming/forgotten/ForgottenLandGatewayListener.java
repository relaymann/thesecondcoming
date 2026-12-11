package dev.secondcoming.forgotten;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForgottenLandGatewayListener implements Listener {
    private final ForgottenLandService dimension;
    private final ForgottenLandDataStore store;
    private final NamespacedKey gatewayKey;

    public ForgottenLandGatewayListener(JavaPlugin plugin, ForgottenLandService dimension, ForgottenLandDataStore store) {
        this.dimension = dimension;
        this.store = store;
        this.gatewayKey = new NamespacedKey(plugin, "gateway_kind");
    }

    @EventHandler
    public void onGatewayInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
            || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Block block = event.getClickedBlock();
        if (!(block.getState() instanceof TileState tile)) {
            return;
        }
        String kind = tile.getPersistentDataContainer().get(gatewayKey, PersistentDataType.STRING);
        if (kind == null) {
            return;
        }

        Player player = event.getPlayer();
        event.setCancelled(true);
        if ("entrance".equals(kind) && !dimension.isForgottenLand(player.getWorld())) {
            dimension.enter(player);
        } else if (("exit".equals(kind) || "entrance_return".equals(kind))
            && dimension.isForgottenLand(player.getWorld())) {
            returnThroughEntrance(player);
        }
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        if (dimension.isForgottenLand(event.getFrom().getWorld())
            || (event.getTo() != null && dimension.isForgottenLand(event.getTo().getWorld()))) {
            event.setCancelled(true);
        }
    }

    private void returnThroughEntrance(Player player) {
        ForgottenLandDataStore.GatewayLocation saved = store.getLocation("entrance");
        if (saved == null) {
            World overworld = player.getServer().getWorlds().stream()
                .filter(world -> world.getEnvironment() == World.Environment.NORMAL && !dimension.isForgottenLand(world))
                .findFirst()
                .orElse(player.getServer().getWorlds().getFirst());
            player.teleport(overworld.getSpawnLocation());
            return;
        }
        World world = player.getServer().getWorld(saved.worldName());
        if (world == null) {
            world = player.getServer().getWorlds().stream()
                .filter(candidate -> candidate.getEnvironment() == World.Environment.NORMAL && !dimension.isForgottenLand(candidate))
                .findFirst()
                .orElse(player.getServer().getWorlds().getFirst());
        }
        Location destination = new Location(world, saved.x() + 0.5, saved.y(), saved.z() + 0.5, saved.yaw(), saved.pitch());
        player.teleport(destination);
    }
}
