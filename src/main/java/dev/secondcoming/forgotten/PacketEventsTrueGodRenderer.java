package dev.secondcoming.forgotten;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public final class PacketEventsTrueGodRenderer implements TrueGodManifestation.Renderer {
    private static final AtomicInteger ENTITY_IDS = new AtomicInteger(1_500_000_000);

    @Override
    public int spawn(Player viewer, Location location, float yaw) {
        int entityId = ENTITY_IDS.getAndIncrement();
        UUID entityUuid = UUID.randomUUID();
        Vector3d position = new Vector3d(location.getX(), location.getY(), location.getZ());
        Vector3d velocity = new Vector3d(0.0, 0.0, 0.0);

        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
            new WrapperPlayServerSpawnLivingEntity(
                entityId,
                entityUuid,
                EntityTypes.ARMOR_STAND,
                position,
                yaw,
                0.0f,
                0.0f,
                velocity,
                List.of()
            )
        );

        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
            new WrapperPlayServerEntityEquipment(entityId, List.of(
                new Equipment(EquipmentSlot.HELMET, SpigotConversionUtil.fromBukkitItemStack(trueGodHead())),
                new Equipment(EquipmentSlot.CHEST_PLATE, SpigotConversionUtil.fromBukkitItemStack(whiteArmor(Material.LEATHER_CHESTPLATE))),
                new Equipment(EquipmentSlot.LEGGINGS, SpigotConversionUtil.fromBukkitItemStack(whiteArmor(Material.LEATHER_LEGGINGS))),
                new Equipment(EquipmentSlot.BOOTS, SpigotConversionUtil.fromBukkitItemStack(whiteArmor(Material.LEATHER_BOOTS)))
            ))
        );
        return entityId;
    }

    @Override
    public void lookAt(Player viewer, int entityId, float yaw) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
            new WrapperPlayServerEntityHeadLook(entityId, yaw));
    }

    @Override
    public void hideFrom(Player player) {
    }

    @Override
    public void destroy(Player viewer, int entityId) {
        if (viewer.isOnline()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(
                viewer, new WrapperPlayServerDestroyEntities(entityId));
        }
    }

    private static ItemStack trueGodHead() {
        ItemStack item = new ItemStack(Material.WHITE_CONCRETE);
        if (item.getItemMeta() instanceof org.bukkit.inventory.meta.ItemMeta meta) {
            meta.setItemModel(new org.bukkit.NamespacedKey("secondcoming", "true_god_head"));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack whiteArmor(Material material) {
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.WHITE);
            item.setItemMeta(meta);
        }
        return item;
    }
}
