package dev.secondcoming.forgotten;

import org.bukkit.Material;
import org.bukkit.HeightMap;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Random;

public final class ForgottenLandUndergroundGenerator implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;
    private final ForgottenLandGenerationProtection protection;

    public ForgottenLandUndergroundGenerator(JavaPlugin plugin, ForgottenLandService dimension, ForgottenLandGenerationProtection protection) {
        this.plugin = plugin;
        this.dimension = dimension;
        this.protection = protection;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk()
            || !dimension.isForgottenLand(event.getWorld())
            || !plugin.getConfig().getBoolean("forgotten-land.structures.enabled", true)
            || !plugin.getConfig().getBoolean("forgotten-land.structures.underground.enabled", true)) {
            return;
        }

        int chunkX = event.getChunk().getX();
        int chunkZ = event.getChunk().getZ();
        int regionSize = Math.max(16,
            plugin.getConfig().getInt("forgotten-land.structures.underground.region-size-chunks", 64));
        int regionX = Math.floorDiv(chunkX, regionSize);
        int regionZ = Math.floorDiv(chunkZ, regionSize);
        Random region = new Random(mix(event.getWorld().getSeed(), regionX, regionZ, 0x7C3A2D91L));
        int anchorX = regionX * regionSize + region.nextInt(regionSize);
        int anchorZ = regionZ * regionSize + region.nextInt(regionSize);
        double chance = Math.max(0.0, Math.min(1.0,
            plugin.getConfig().getDouble("forgotten-land.structures.underground.region-chance", 0.08)));
        if (anchorX != chunkX || anchorZ != chunkZ || region.nextDouble() >= chance) {
            return;
        }

        Random random = new Random(mix(event.getWorld().getSeed(), chunkX, chunkZ, 0x61C8864680B583EBL));
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        int y = 20 + random.nextInt(17);
        if (!isNatural(event.getWorld(), x, y, z)
            || !hasNaturalSurfaceAccess(event.getWorld(), x + 3, z + 3)
            || !protection.claim(event.getWorld(), x - 5, x + 5, z - 5, z + 5)) {
            return;
        }

        switch (random.nextInt(4)) {
            case 0 -> buildCatacomb(event.getWorld(), x, y, z);
            case 1 -> buildLibrary(event.getWorld(), x, y, z);
            case 2 -> buildPrison(event.getWorld(), x, y, z);
            default -> buildSealedChamber(event.getWorld(), x, y, z);
        }
        buildAccessShaft(event.getWorld(), x, y, z);
    }

    private boolean hasNaturalSurfaceAccess(World world, int x, int z) {
        int surfaceY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (world.getHighestBlockYAt(x + dx, z + dz, HeightMap.MOTION_BLOCKING) != surfaceY) {
                    return false;
                }
                Material ground = world.getBlockAt(x + dx, surfaceY, z + dz).getType();
                if (ground != Material.GRASS_BLOCK && ground != Material.DIRT) {
                    return false;
                }
                if (!world.getBlockAt(x + dx, surfaceY + 1, z + dz).getType().isAir()
                    || !world.getBlockAt(x + dx, surfaceY + 2, z + dz).getType().isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    private void buildAccessShaft(World world, int x, int y, int z) {
        int shaftX = x + 3;
        int shaftZ = z + 3;
        int surfaceY = world.getHighestBlockYAt(shaftX, shaftZ, HeightMap.MOTION_BLOCKING);
        for (int level = y + 1; level < surfaceY; level++) {
            world.getBlockAt(shaftX, level, shaftZ).setType(Material.LADDER, false);
            world.getBlockAt(shaftX + 1, level, shaftZ).setType(Material.STONE_BRICKS, false);
            BlockData ladderData = world.getBlockAt(shaftX, level, shaftZ).getBlockData();
            if (ladderData instanceof Directional directional) {
                directional.setFacing(BlockFace.WEST);
                world.getBlockAt(shaftX, level, shaftZ).setBlockData(ladderData, false);
            }
        }
        world.getBlockAt(shaftX, surfaceY, shaftZ).setType(Material.AIR, false);
        Material[] rim = {Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS, Material.STONE_BRICKS};
        int[][] offsets = {{-1,-1},{0,-1},{1,-1},{-1,0},{1,0},{-1,1},{0,1},{1,1}};
        Random random = new Random(mix(world.getSeed(), shaftX, shaftZ, 0x3C6EF372L));
        for (int[] offset : offsets) {
            world.getBlockAt(shaftX + offset[0], surfaceY, shaftZ + offset[1])
                .setType(rim[random.nextInt(rim.length)], false);
        }
    }

    private boolean isNatural(World world, int x, int y, int z) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                for (int dy = -1; dy <= 6; dy++) {
                    if (world.getBlockAt(x + dx, y + dy, z + dz).getType() != Material.STONE) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void shell(World world, int x, int y, int z, Material floor, Material wall, Material roof) {
        fill(world, x - 5, y, z - 5, x + 5, y, z + 5, floor);
        fill(world, x - 5, y + 1, z - 5, x + 5, y + 5, z + 5, Material.AIR);
        for (int level = 1; level <= 5; level++) {
            for (int offset = -5; offset <= 5; offset++) {
                set(world, x + offset, y + level, z - 5, wall);
                set(world, x + offset, y + level, z + 5, wall);
                set(world, x - 5, y + level, z + offset, wall);
                set(world, x + 5, y + level, z + offset, wall);
            }
        }
        fill(world, x - 5, y + 6, z - 5, x + 5, y + 6, z + 5, roof);
        fill(world, x - 1, y + 1, z + 5, x + 1, y + 3, z + 5, Material.AIR);
    }

    private void buildCatacomb(World world, int x, int y, int z) {
        shell(world, x, y, z, Material.POLISHED_ANDESITE, Material.MOSSY_STONE_BRICKS, Material.STONE_BRICKS);
        for (int side : new int[]{-4, 4}) {
            int backWallX = x + side + (side < 0 ? -1 : 1);
            for (int offset : new int[]{-3, 0, 3}) {
                for (int level = 1; level <= 3; level++) {
                    set(world, x + side, y + level, z + offset - 1, Material.MOSSY_STONE_BRICKS);
                    set(world, x + side, y + level, z + offset + 1, Material.MOSSY_STONE_BRICKS);
                }
                fill(world, x + side, y + 1, z + offset, x + side, y + 2, z + offset, Material.AIR);
                set(world, backWallX, y + 1, z + offset, Material.CHISELED_STONE_BRICKS);
                set(world, backWallX, y + 2, z + offset, Material.CHISELED_STONE_BRICKS);
            }
        }
        fill(world, x - 1, y + 1, z - 4, x + 1, y + 3, z + 4, Material.AIR);
        set(world, x, y + 4, z, Material.SOUL_LANTERN);
    }

    private void buildLibrary(World world, int x, int y, int z) {
        shell(world, x, y, z, Material.DEEPSLATE_TILES, Material.DEEPSLATE_BRICKS, Material.POLISHED_DEEPSLATE);
        for (int side : new int[]{-4, 4}) {
            fill(world, x + side, y + 1, z - 3, x + side, y + 4, z + 3, Material.BOOKSHELF);
        }
        for (int offset : new int[]{-3, 0, 3}) {
            fill(world, x + offset, y + 1, z - 2, x + offset, y + 2, z + 2, Material.BOOKSHELF);
        }
        fill(world, x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, Material.OAK_PLANKS);
        set(world, x, y + 4, z, Material.SOUL_LANTERN);
    }

    private void buildPrison(World world, int x, int y, int z) {
        shell(world, x, y, z, Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS, Material.DEEPSLATE_TILES);
        for (int side : new int[]{-3, 0, 3}) {
            for (int offset = -4; offset <= 4; offset++) {
                if (offset == 0) {
                    continue;
                }
                set(world, x + side, y + 1, z + offset, Material.IRON_BARS);
                set(world, x + side, y + 2, z + offset, Material.IRON_BARS);
                set(world, x + side, y + 3, z + offset, Material.IRON_BARS);
            }
        }
        placeDoor(world, x - 4, y + 1, z);
        placeDoor(world, x + 4, y + 1, z);
        set(world, x, y + 4, z, Material.SOUL_LANTERN);
    }

    private void buildSealedChamber(World world, int x, int y, int z) {
        shell(world, x, y, z, Material.POLISHED_BLACKSTONE_BRICKS,
            Material.POLISHED_BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS);
        fill(world, x - 2, y + 1, z - 2, x + 2, y + 1, z + 2, Material.CRYING_OBSIDIAN);
        fill(world, x - 1, y + 2, z - 1, x + 1, y + 4, z + 1, Material.AIR);
        fill(world, x - 1, y + 2, z - 1, x + 1, y + 2, z + 1, Material.OBSIDIAN);
        set(world, x, y + 3, z, Material.CRYING_OBSIDIAN);
        for (int side : new int[]{-4, 4}) {
            set(world, x + side, y + 1, z, Material.SOUL_LANTERN);
        }
    }

    private void placeDoor(World world, int x, int y, int z) {
        org.bukkit.block.data.type.Door lower =
            (org.bukkit.block.data.type.Door) Material.IRON_DOOR.createBlockData();
        lower.setHalf(org.bukkit.block.data.Bisected.Half.BOTTOM);
        world.getBlockAt(x, y, z).setBlockData(lower, false);
        org.bukkit.block.data.type.Door upper =
            (org.bukkit.block.data.type.Door) lower.clone();
        upper.setHalf(org.bukkit.block.data.Bisected.Half.TOP);
        world.getBlockAt(x, y + 1, z).setBlockData(upper, false);
    }

    private void fill(World world, int minX, int minY, int minZ,
                      int maxX, int maxY, int maxZ, Material material) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    set(world, x, y, z, material);
                }
            }
        }
    }

    private void set(World world, int x, int y, int z, Material material) {
        world.getBlockAt(x, y, z).setType(material, false);
    }

    private long mix(long seed, int x, int z, long salt) {
        long value = seed ^ ((long) x * 341873128712L) ^ ((long) z * 132897987541L) ^ salt;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
