package dev.secondcoming.forgotten;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForgottenLandGenerationProtection implements Listener {
    private final NamespacedKey freshKey;
    private final NamespacedKey claimedKey;

    public ForgottenLandGenerationProtection(JavaPlugin plugin) {
        freshKey = new NamespacedKey(plugin, "generation_fresh");
        claimedKey = new NamespacedKey(plugin, "generation_claimed");
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (event.isNewChunk()) {
            Chunk chunk = event.getChunk();
            chunk.getPersistentDataContainer().set(freshKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        markModified(event.getBlock());
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        markModified(event.getBlock());
    }

    @EventHandler
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        markModified(event.getBlock());
    }

    @EventHandler
    public void onBucketFill(PlayerBucketFillEvent event) {
        markModified(event.getBlock());
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent event) {
        for (Block block : event.blockList()) {
            markModified(block);
        }
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent event) {
        for (Block block : event.blockList()) {
            markModified(block);
        }
    }

    @EventHandler
    public void onPistonExtend(BlockPistonExtendEvent event) {
        markModified(event.getBlock());
        for (Block block : event.getBlocks()) {
            markModified(block);
        }
    }

    @EventHandler
    public void onPistonRetract(BlockPistonRetractEvent event) {
        markModified(event.getBlock());
        for (Block block : event.getBlocks()) {
            markModified(block);
        }
    }

    public boolean isAvailable(World world, int minX, int maxX, int minZ, int maxZ) {
        int minChunkX = Math.floorDiv(minX, 16);
        int maxChunkX = Math.floorDiv(maxX, 16);
        int minChunkZ = Math.floorDiv(minZ, 16);
        int maxChunkZ = Math.floorDiv(maxZ, 16);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!world.isChunkLoaded(chunkX, chunkZ)) {
                    return false;
                }
                Chunk chunk = world.getChunkAt(chunkX, chunkZ);
                if (chunk.getPersistentDataContainer().getOrDefault(
                    freshKey, PersistentDataType.BYTE, (byte) 0) != 1
                    || chunk.getPersistentDataContainer().has(claimedKey, PersistentDataType.BYTE)) {
                    return false;
                }
            }
        }
        return true;
    }

    public boolean claim(World world, int minX, int maxX, int minZ, int maxZ) {
        if (!isAvailable(world, minX, maxX, minZ, maxZ)) {
            return false;
        }
        int minChunkX = Math.floorDiv(minX, 16);
        int maxChunkX = Math.floorDiv(maxX, 16);
        int minChunkZ = Math.floorDiv(minZ, 16);
        int maxChunkZ = Math.floorDiv(maxZ, 16);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                Chunk chunk = world.getChunkAt(chunkX, chunkZ);
                chunk.getPersistentDataContainer().set(claimedKey, PersistentDataType.BYTE, (byte) 1);
                chunk.getPersistentDataContainer().set(freshKey, PersistentDataType.BYTE, (byte) 0);
            }
        }
        return true;
    }

    private void markModified(Block block) {
        markModified(block.getChunk());
    }

    private void markModified(Chunk chunk) {
        chunk.getPersistentDataContainer().set(freshKey, PersistentDataType.BYTE, (byte) 0);
    }
}
