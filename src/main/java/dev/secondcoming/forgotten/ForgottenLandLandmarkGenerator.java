package dev.secondcoming.forgotten;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Bell;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Random;

public final class ForgottenLandLandmarkGenerator implements Listener {
    private static final int REGION_SIZE = 96;
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;

    public ForgottenLandLandmarkGenerator(JavaPlugin plugin, ForgottenLandService dimension) {
        this.plugin = plugin;
        this.dimension = dimension;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk() || !dimension.isForgottenLand(event.getWorld())
            || !plugin.getConfig().getBoolean("forgotten-land.structures.landmarks.enabled", true)) {
            return;
        }

        World world = event.getWorld();
        int chunkX = event.getChunk().getX();
        int chunkZ = event.getChunk().getZ();
        int regionX = Math.floorDiv(chunkX, REGION_SIZE);
        int regionZ = Math.floorDiv(chunkZ, REGION_SIZE);

        for (int rx = regionX - 1; rx <= regionX + 1; rx++) {
            for (int rz = regionZ - 1; rz <= regionZ + 1; rz++) {
                Candidate candidate = candidate(world.getSeed(), rx, rz);
                if (!candidate.selected()
                    || Math.abs(chunkX - candidate.chunkX()) > 1
                    || Math.abs(chunkZ - candidate.chunkZ()) > 1) {
                    continue;
                }
                tryBuild(world, candidate);
            }
        }
    }

    private Candidate candidate(long seed, int regionX, int regionZ) {
        Random region = new Random(mix(seed, regionX, regionZ, 0x2C9277B5L));
        int x = regionX * REGION_SIZE + region.nextInt(REGION_SIZE);
        int z = regionZ * REGION_SIZE + region.nextInt(REGION_SIZE);
        double chance = Math.max(0.0, Math.min(1.0,
            plugin.getConfig().getDouble("forgotten-land.structures.landmarks.region-chance", 0.52)));
        return new Candidate(region.nextDouble() < chance, x, z,
            new Random(mix(seed, x, z, 0x61C8864680B583EBL)));
    }

    private void tryBuild(World world, Candidate candidate) {
        int anchorX = candidate.chunkX();
        int anchorZ = candidate.chunkZ();
        for (int x = anchorX - 1; x <= anchorX + 1; x++) {
            for (int z = anchorZ - 1; z <= anchorZ + 1; z++) {
                if (!world.isChunkLoaded(x, z)) {
                    return;
                }
            }
        }

        int centerX = (anchorX << 4) + 8;
        int centerZ = (anchorZ << 4) + 8;
        int groundY = world.getHighestBlockYAt(centerX, centerZ);
        if (!isClear(world, centerX, groundY, centerZ)) {
            return;
        }

        int type = candidate.random().nextInt(4);
        switch (type) {
            case 0 -> buildCathedral(world, centerX, groundY, centerZ);
            case 1 -> buildCastle(world, centerX, groundY, centerZ);
            case 2 -> buildMonastery(world, centerX, groundY, centerZ);
            default -> buildFallenCity(world, centerX, groundY, centerZ);
        }
        Block marker = world.getBlockAt(centerX, groundY + 1, centerZ);
        marker.setType(Material.BELL, false);
        if (marker.getState() instanceof TileState tile) {
            tile.getPersistentDataContainer().set(
                new org.bukkit.NamespacedKey(plugin, "landmark"),
                PersistentDataType.BYTE,
                (byte) 1
            );
            tile.update(true, false);
        }
    }

    private boolean isClear(World world, int x, int y, int z) {
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                if (world.getBlockAt(x + dx, y, z + dz).getType() != Material.GRASS_BLOCK) {
                    return false;
                }
                for (int dy = 1; dy <= 18; dy++) {
                    Material type = world.getBlockAt(x + dx, y + dy, z + dz).getType();
                    if (type != Material.AIR && type != Material.LIGHT) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void buildCathedral(World world, int x, int y, int z) {
        fill(world, x - 15, y, z - 19, x + 15, y, z + 19, Material.POLISHED_ANDESITE);
        for (int level = 1; level <= 9; level++) {
            for (int offset = -15; offset <= 15; offset++) {
                set(world, x + offset, y + level, z - 19, Material.STONE_BRICKS);
                set(world, x + offset, y + level, z + 19, Material.MOSSY_STONE_BRICKS);
                set(world, x - 15, y + level, z + offset, Material.STONE_BRICKS);
                set(world, x + 15, y + level, z + offset, Material.STONE_BRICKS);
            }
        }
        for (int side : new int[]{-10, 10}) {
            for (int length = -14; length <= 14; length += 7) {
                pillar(world, x + side, y + 1, z + length, 8, Material.STONE_BRICKS);
            }
        }
        for (int side : new int[]{-5, 5}) {
            for (int length = -10; length <= 10; length += 5) {
                fill(world, x + side - 1, y, z + length - 1,
                    x + side + 1, y, z + length + 1, Material.MOSSY_STONE_BRICKS);
                pillar(world, x + side, y + 1, z + length, 6, Material.CRACKED_STONE_BRICKS);
            }
        }
        for (int row = -7; row <= 7; row += 3) {
            for (int side : new int[]{-3, 3}) {
                fill(world, x + side - 1, y, z + row - 1,
                    x + side + 1, y, z + row + 1, Material.SPRUCE_PLANKS);
            }
        }
        fill(world, x - 2, y, z - 17, x + 2, y, z - 13, Material.POLISHED_DIORITE);
        pillar(world, x, y + 1, z - 15, 3, Material.QUARTZ_PILLAR);
        set(world, x, y + 4, z - 15, Material.SEA_LANTERN);
        for (int side : new int[]{-12, 12}) {
            for (int level = 3; level <= 6; level++) {
                set(world, x + side, y + level, z - 8, Material.BLUE_STAINED_GLASS);
                set(world, x + side, y + level, z + 8, Material.BLUE_STAINED_GLASS);
            }
        }
        buildTower(world, x - 11, y, z + 17, 7, 16);
        buildTower(world, x + 11, y, z + 17, 7, 16);
        fill(world, x - 15, y + 10, z - 19, x + 15, y + 10, z + 19, Material.STONE_BRICK_SLAB);
        fill(world, x - 1, y + 1, z + 19, x + 1, y + 2, z + 19, Material.AIR);
    }

    private void buildCastle(World world, int x, int y, int z) {
        fill(world, x - 18, y, z - 18, x + 18, y, z + 18, Material.COBBLESTONE);
        for (int level = 1; level <= 5; level++) {
            for (int offset = -18; offset <= 18; offset++) {
                set(world, x + offset, y + level, z - 18, Material.STONE_BRICKS);
                set(world, x + offset, y + level, z + 18, Material.MOSSY_STONE_BRICKS);
                set(world, x - 18, y + level, z + offset, Material.STONE_BRICKS);
                set(world, x + 18, y + level, z + offset, Material.STONE_BRICKS);
            }
        }
        for (int[] corner : new int[][]{{-18,-18},{-18,18},{18,-18},{18,18}}) {
            buildTower(world, x + corner[0], y, z + corner[1], 7, 15);
        }
        fill(world, x - 8, y, z - 8, x + 8, y, z + 8, Material.STONE_BRICKS);
        for (int level = 1; level <= 9; level++) {
            for (int offset = -8; offset <= 8; offset++) {
                set(world, x + offset, y + level, z - 8, Material.STONE_BRICKS);
                set(world, x + offset, y + level, z + 8, Material.MOSSY_STONE_BRICKS);
                set(world, x - 8, y + level, z + offset, Material.STONE_BRICKS);
                set(world, x + 8, y + level, z + offset, Material.STONE_BRICKS);
            }
        }
        for (int level = 1; level <= 2; level++) {
            fill(world, x - 7, y + level, z - 7, x + 7, y + level, z + 7, Material.AIR);
        }
        fill(world, x - 7, y + 3, z - 7, x + 7, y + 3, z + 7, Material.OAK_PLANKS);
        fill(world, x - 7, y + 6, z - 7, x + 7, y + 6, z + 7, Material.SPRUCE_PLANKS);
        fill(world, x - 2, y, z + 18, x + 2, y + 4, z + 18, Material.AIR);
        set(world, x - 4, y + 1, z - 4, Material.CRAFTING_TABLE);
        set(world, x + 4, y + 1, z - 4, Material.FURNACE);
        set(world, x - 4, y + 1, z + 4, Material.BARREL);
        set(world, x + 4, y + 1, z + 4, Material.WHITE_BED);
        set(world, x, y + 4, z, Material.CHANDELIER);
    }

    private void buildMonastery(World world, int x, int y, int z) {
        fill(world, x - 14, y, z - 16, x + 14, y, z + 16, Material.STONE_BRICKS);
        for (int side : new int[]{-14, 14}) {
            for (int level = 1; level <= 6; level++) {
                fill(world, x + side, y + level, z - 16, x + side, y + level, z + 16,
                    Material.MOSSY_STONE_BRICKS);
            }
        }
        for (int side : new int[]{-14, 14}) {
            for (int length = -12; length <= 12; length += 6) {
                pillar(world, x + side, y + 1, z + length, 7, Material.STONE_BRICKS);
                pillar(world, x + (side / 2), y + 1, z + length, 5, Material.MOSSY_STONE_BRICKS);
            }
        }
        for (int level = 1; level <= 6; level++) {
            for (int offset = -14; offset <= 14; offset++) {
                set(world, x + offset, y + level, z - 16, Material.STONE_BRICKS);
                set(world, x + offset, y + level, z + 16, Material.STONE_BRICKS);
            }
        }
        fill(world, x - 9, y, z - 10, x + 9, y, z + 10, Material.MOSS_BLOCK);
        fill(world, x - 4, y, z - 4, x + 4, y, z + 4, Material.STONE_BRICKS);
        buildHouseRoom(world, x - 9, y + 1, z - 12, 5, 3, Material.SPRUCE_PLANKS);
        buildHouseRoom(world, x + 9, y + 1, z - 12, 5, 3, Material.SPRUCE_PLANKS);
        buildHouseRoom(world, x - 9, y + 1, z + 12, 5, 3, Material.SPRUCE_PLANKS);
        buildHouseRoom(world, x + 9, y + 1, z + 12, 5, 3, Material.SPRUCE_PLANKS);
        set(world, x, y + 1, z, Material.CHISELED_STONE_BRICKS);
        set(world, x, y + 2, z, Material.LANTERN);
        fill(world, x - 14, y + 7, z - 16, x + 14, y + 7, z + 16, Material.STONE_BRICK_SLAB);
    }

    private void buildFallenCity(World world, int x, int y, int z) {
        fill(world, x - 21, y, z - 21, x + 21, y, z + 21, Material.COARSE_DIRT);
        fill(world, x - 2, y, z - 21, x + 2, y, z + 21, Material.COBBLESTONE);
        fill(world, x - 21, y, z - 2, x + 21, y, z + 2, Material.COBBLESTONE);
        for (int[] house : new int[][]{
            {-12,-12,4,5},{0,-12,5,6},{12,-12,4,5},
            {-12,12,5,6},{0,12,4,5},{12,12,5,6}
        }) {
            buildHouseRoom(world, x + house[0], y + 1, z + house[1], house[2], house[3], Material.OAK_PLANKS);
        }
        fill(world, x - 4, y, z - 4, x + 4, y, z + 4, Material.STONE_BRICKS);
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                pillar(world, x + dx, y + 1, z + dz, 2 + Math.abs(dx + dz) % 4, Material.MOSSY_STONE_BRICKS);
            }
        }
        set(world, x, y + 1, z, Material.WATER_CAULDRON);
    }

    private void buildTower(World world, int x, int y, int z, int radius, int height) {
        for (int level = 1; level <= height; level++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) == radius || Math.abs(dz) == radius) {
                        set(world, x + dx, y + level, z + dz,
                            level % 4 == 0 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS);
                    }
                }
            }
        }
        fill(world, x - radius - 1, y + height + 1, z - radius - 1,
            x + radius + 1, y + height + 1, z + radius + 1, Material.STONE_BRICK_SLAB);
        fill(world, x - radius + 1, y + 1, z - radius + 1,
            x + radius - 1, y + height - 1, z + radius - 1, Material.AIR);
        fill(world, x - radius + 1, y + 1, z - radius + 1,
            x + radius - 1, y + 1, z + radius - 1, Material.SPRUCE_PLANKS);
        set(world, x, y + 2, z, Material.LADDER);
        set(world, x, y + 3, z, Material.LADDER);
    }

    private void buildHouseRoom(World world, int x, int y, int z, int halfWidth, int halfDepth, Material floor) {
        fill(world, x - halfWidth, y - 1, z - halfDepth, x + halfWidth, y - 1, z + halfDepth, floor);
        for (int level = 0; level <= 3; level++) {
            for (int dx = -halfWidth; dx <= halfWidth; dx++) {
                for (int dz = -halfDepth; dz <= halfDepth; dz++) {
                    if (Math.abs(dx) == halfWidth || Math.abs(dz) == halfDepth) {
                        if (level == 0 && dx == 0 && dz == halfDepth) {
                            continue;
                        }
                        set(world, x + dx, y + level, z + dz,
                            level == 3 ? Material.SPRUCE_PLANKS : Material.MOSSY_STONE_BRICKS);
                    }
                }
            }
        }
        fill(world, x - halfWidth + 1, y, z - halfDepth + 1,
            x + halfWidth - 1, y + 2, z + halfDepth - 1, Material.AIR);
        set(world, x, y, z + halfDepth, Material.AIR);
        set(world, x - 1, y, z - 1, Material.BARREL);
        set(world, x + 1, y, z - 1, Material.CRAFTING_TABLE);
        set(world, x, y, z + 1, Material.WHITE_BED);
    }

    private void pillar(World world, int x, int y, int z, int height, Material material) {
        for (int level = 0; level < height; level++) {
            set(world, x, y + level, z, material);
        }
    }

    private void fill(World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Material material) {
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

    private record Candidate(boolean selected, int chunkX, int chunkZ, Random random) {
    }
}
