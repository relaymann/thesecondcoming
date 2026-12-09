package dev.secondcoming.forgotten;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Bed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Random;

public final class ForgottenLandLandmarkGenerator implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;
    private final ForgottenLandGenerationProtection protection;

    public ForgottenLandLandmarkGenerator(JavaPlugin plugin, ForgottenLandService dimension, ForgottenLandGenerationProtection protection) {
        this.plugin = plugin;
        this.dimension = dimension;
        this.protection = protection;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk() || !dimension.isForgottenLand(event.getWorld())
            || !plugin.getConfig().getBoolean("forgotten-land.structures.enabled", true)
            || !plugin.getConfig().getBoolean("forgotten-land.structures.landmarks.enabled", true)) {
            return;
        }

        World world = event.getWorld();
        int chunkX = event.getChunk().getX();
        int chunkZ = event.getChunk().getZ();
        int regionSize = Math.max(32, plugin.getConfig().getInt("forgotten-land.structures.landmarks.region-size-chunks", 128));
        int regionX = Math.floorDiv(chunkX, regionSize);
        int regionZ = Math.floorDiv(chunkZ, regionSize);

        for (int rx = regionX - 1; rx <= regionX + 1; rx++) {
            for (int rz = regionZ - 1; rz <= regionZ + 1; rz++) {
                Candidate candidate = candidate(world.getSeed(), rx, rz, regionSize);
                if (!candidate.selected()
                    || Math.abs(chunkX - candidate.chunkX()) > 2
                    || Math.abs(chunkZ - candidate.chunkZ()) > 2) {
                    continue;
                }
                tryBuild(world, candidate);
            }
        }
    }

    private Candidate candidate(long seed, int regionX, int regionZ, int regionSize) {
        Random region = new Random(mix(seed, regionX, regionZ, 0x2C9277B5L));
        int x = regionX * regionSize + region.nextInt(regionSize);
        int z = regionZ * regionSize + region.nextInt(regionSize);
        double chance = Math.max(0.0, Math.min(1.0,
            plugin.getConfig().getDouble("forgotten-land.structures.landmarks.region-chance", 0.52)));
        return new Candidate(region.nextDouble() < chance, x, z,
            new Random(mix(seed, x, z, 0x61C8864680B583EBL)));
    }

    private void tryBuild(World world, Candidate candidate) {
        int anchorX = candidate.chunkX();
        int anchorZ = candidate.chunkZ();
        for (int x = anchorX - 2; x <= anchorX + 2; x++) {
            for (int z = anchorZ - 2; z <= anchorZ + 2; z++) {
                if (!world.isChunkLoaded(x, z)) {
                    return;
                }
            }
        }

        int centerX = (anchorX << 4) + 8;
        int centerZ = (anchorZ << 4) + 8;
        int groundY = world.getHighestBlockYAt(centerX, centerZ, HeightMap.MOTION_BLOCKING);
        if (!protection.isAvailable(world, centerX - 26, centerX + 26, centerZ - 26, centerZ + 26)
            || !isClear(world, centerX, groundY, centerZ)) {
            return;
        }

        if (!protection.claim(world, centerX - 26, centerX + 26, centerZ - 26, centerZ + 26)) {
            return;
        }
        int type = candidate.random().nextInt(8);
        switch (type) {
            case 0 -> buildCathedral(world, centerX, groundY, centerZ);
            case 1 -> buildCastle(world, centerX, groundY, centerZ);
            case 2 -> buildMonastery(world, centerX, groundY, centerZ);
            case 3 -> buildFallenCity(world, centerX, groundY, centerZ);
            case 4 -> buildWatcher(world, centerX, groundY, centerZ);
            case 5 -> buildSevenAltars(world, centerX, groundY, centerZ);
            case 6 -> buildThreshold(world, centerX, groundY, centerZ);
            default -> buildLastResidence(world, centerX, groundY, centerZ);
        }

    }

    private boolean isClear(World world, int x, int y, int z) {
        for (int dx = -26; dx <= 26; dx++) {
            for (int dz = -26; dz <= 26; dz++) {
                if (world.getBlockAt(x + dx, y, z + dz).getType() != Material.GRASS_BLOCK) {
                    return false;
                }
                for (int dy = 1; dy <= 26; dy++) {
                    Material type = world.getBlockAt(x + dx, y + dy, z + dz).getType();
                    if (type != Material.AIR && type != Material.LIGHT) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void buildWatcher(World world, int x, int y, int z) {
        fill(world, x - 7, y, z - 7, x + 7, y, z + 7, Material.MOSSY_STONE_BRICKS);
        for (int level = 1; level <= 5; level++) {
            fill(world, x - 5, y + level, z - 5, x + 5, y + level, z + 5, Material.STONE_BRICKS);
        }
        fill(world, x - 3, y + 6, z - 3, x + 3, y + 6, z + 3, Material.CHISELED_STONE_BRICKS);
        for (int level = 7; level <= 17; level++) {
            fill(world, x - 2, y + level, z - 2, x + 2, y + level, z + 2,
                level < 14 ? Material.QUARTZ_PILLAR : Material.SMOOTH_QUARTZ);
        }
        fill(world, x - 4, y + 18, z - 3, x + 4, y + 21, z + 3, Material.QUARTZ_BLOCK);
        fill(world, x - 8, y + 12, z - 1, x + 8, y + 14, z + 1, Material.QUARTZ_PILLAR);
        set(world, x - 1, y + 19, z - 3, Material.SEA_LANTERN);
        set(world, x + 1, y + 19, z - 3, Material.SEA_LANTERN);
        for (int side : new int[]{-6, 6}) {
            pillar(world, x + side, y + 8, z, 5, Material.STONE_BRICKS);
        }
    }

    private void buildSevenAltars(World world, int x, int y, int z) {
        fill(world, x - 16, y, z - 16, x + 16, y, z + 16, Material.MOSSY_STONE_BRICKS);
        int[][] positions = {
            {0,-11},{9,-6},{9,6},{0,11},{-9,6},{-9,-6},{0,0}
        };
        Material[] stones = {
            Material.QUARTZ_BLOCK, Material.CALCITE, Material.POLISHED_DIORITE,
            Material.SMOOTH_QUARTZ, Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS,
            Material.CHISELED_STONE_BRICKS
        };
        for (int index = 0; index < positions.length; index++) {
            int ax = x + positions[index][0];
            int az = z + positions[index][1];
            fill(world, ax - 3, y, az - 3, ax + 3, y, az + 3, stones[index]);
            for (int level = 1; level <= 3; level++) {
                fill(world, ax - 2, y + level, az - 2, ax + 2, y + level, az + 2, stones[index]);
            }
            fill(world, ax - 1, y + 4, az - 1, ax + 1, y + 4, az + 1, Material.CHISELED_QUARTZ_BLOCK);
            set(world, ax, y + 5, az, Material.SEA_LANTERN);
            for (int side : new int[]{-2, 2}) {
                set(world, ax + side, y + 1, az, Material.QUARTZ_STAIRS);
                set(world, ax, y + 1, az + side, Material.QUARTZ_STAIRS);
            }
        }
        for (int angle = 0; angle < 12; angle++) {
            double radians = Math.PI * angle / 6.0;
            int px = x + (int) Math.round(Math.cos(radians) * 15);
            int pz = z + (int) Math.round(Math.sin(radians) * 15);
            pillar(world, px, y + 1, pz, 3, Material.STONE_BRICK_WALL);
        }
    }

    private void buildThreshold(World world, int x, int y, int z) {
        fill(world, x - 18, y, z - 8, x + 18, y, z + 8, Material.POLISHED_BLACKSTONE_BRICKS);
        for (int side : new int[]{-15, 15}) {
            for (int level = 1; level <= 22; level++) {
                fill(world, x + side - 2, y + level, z - 5,
                    x + side + 2, y + level, z + 5, Material.DEEPSLATE_BRICKS);
            }
            for (int level = 1; level <= 18; level++) {
                set(world, x + side, y + level, z - 6, Material.POLISHED_BLACKSTONE_BRICKS);
                set(world, x + side, y + level, z + 6, Material.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        fill(world, x - 15, y + 22, z - 6, x + 15, y + 22, z + 6, Material.POLISHED_BLACKSTONE_BRICKS);
        fill(world, x - 13, y + 1, z - 4, x + 13, y + 1, z + 4, Material.POLISHED_DEEPSLATE);
        for (int side : new int[]{-9, -5, 5, 9}) {
            pillar(world, x + side, y + 2, z, 12, Material.CHISELED_DEEPSLATE);
        }
        fill(world, x - 2, y + 2, z - 2, x + 2, y + 2, z + 2, Material.BLACKSTONE);
        fill(world, x - 1, y + 3, z - 1, x + 1, y + 3, z + 1, Material.CRYING_OBSIDIAN);
        fill(world, x - 1, y + 4, z - 1, x + 1, y + 12, z + 1, Material.AIR);
        for (int side : new int[]{-13, 13}) {
            for (int offset = -4; offset <= 4; offset += 2) {
                set(world, x + side, y + 2, z + offset, Material.SOUL_LANTERN);
            }
        }
    }

    private void buildLastResidence(World world, int x, int y, int z) {
        fill(world, x - 16, y, z - 16, x + 16, y, z + 16, Material.POLISHED_DIORITE);
        for (int level = 1; level <= 7; level++) {
            for (int offset = -16; offset <= 16; offset++) {
                set(world, x + offset, y + level, z - 16, Material.QUARTZ_BRICKS);
                set(world, x + offset, y + level, z + 16, Material.QUARTZ_BRICKS);
                set(world, x - 16, y + level, z + offset, Material.QUARTZ_BRICKS);
                set(world, x + 16, y + level, z + offset, Material.QUARTZ_BRICKS);
            }
        }
        fill(world, x - 11, y, z - 11, x + 11, y, z + 11, Material.SMOOTH_QUARTZ);
        for (int level = 1; level <= 11; level++) {
            for (int offset = -11; offset <= 11; offset++) {
                set(world, x + offset, y + level, z - 11, Material.QUARTZ_BRICKS);
                set(world, x + offset, y + level, z + 11, Material.QUARTZ_BRICKS);
                set(world, x - 11, y + level, z + offset, Material.QUARTZ_BRICKS);
                set(world, x + 11, y + level, z + offset, Material.QUARTZ_BRICKS);
            }
        }
        fill(world, x - 10, y + 1, z - 10, x + 10, y + 4, z + 10, Material.AIR);
        fill(world, x - 10, y + 5, z - 10, x + 10, y + 5, z + 10, Material.QUARTZ_SLAB);
        fill(world, x - 10, y + 6, z - 10, x + 10, y + 9, z + 10, Material.AIR);
        fill(world, x - 5, y + 1, z - 5, x + 5, y + 1, z + 5, Material.SMOOTH_QUARTZ);
        fill(world, x - 2, y + 1, z - 2, x + 2, y + 1, z + 2, Material.CHISELED_QUARTZ_BLOCK);
        set(world, x, y + 2, z, Material.SEA_LANTERN);
        for (int side : new int[]{-8, 8}) {
            for (int offset = -8; offset <= 8; offset += 8) {
                pillar(world, x + side, y + 1, z + offset, 7, Material.QUARTZ_PILLAR);
                pillar(world, x + offset, y + 1, z + side, 7, Material.QUARTZ_PILLAR);
            }
        }
        for (int side : new int[]{-16, 16}) {
            buildTower(world, x + side, y, z + side, 3, 10);
        }
        fill(world, x - 2, y + 1, z + 16, x + 2, y + 3, z + 16, Material.AIR);
        fill(world, x - 2, y + 1, z + 11, x + 2, y + 3, z + 11, Material.AIR);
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
        fill(world, x - 2, y + 1, z + 8, x + 2, y + 2, z + 8, Material.AIR);
        set(world, x - 4, y + 1, z - 4, Material.CRAFTING_TABLE);
        set(world, x + 4, y + 1, z - 4, Material.FURNACE);
        set(world, x - 4, y + 1, z + 4, Material.BARREL);
        placeBed(world, x + 4, y + 1, z + 4);
        set(world, x, y + 4, z, Material.LANTERN);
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
        fill(world, x - 2, y + 1, z + 16, x + 2, y + 3, z + 16, Material.AIR);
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

    private void placeBed(World world, int x, int y, int z) {
        Bed foot = (Bed) Material.WHITE_BED.createBlockData();
        foot.setFacing(BlockFace.SOUTH);
        foot.setPart(Bed.Part.FOOT);
        world.getBlockAt(x, y, z).setBlockData(foot, false);
        Bed head = (Bed) foot.clone();
        head.setPart(Bed.Part.HEAD);
        world.getBlockAt(x, y, z + 1).setBlockData(head, false);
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
        for (int level = 2; level <= height; level++) {
            set(world, x, y + level, z - 1, Material.STONE_BRICKS);
            BlockData ladder = Material.LADDER.createBlockData();
            if (ladder instanceof Directional directional) {
                directional.setFacing(BlockFace.SOUTH);
            }
            world.getBlockAt(x, y + level, z).setBlockData(ladder, false);
        }
        fill(world, x - 1, y + 2, z + radius, x + 1, y + 3, z + radius, Material.AIR);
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
        set(world, x, y + 1, z + halfDepth, Material.AIR);
        set(world, x - 1, y, z - 1, Material.BARREL);
        set(world, x + 1, y, z - 1, Material.CRAFTING_TABLE);
        placeBed(world, x, y, z + 1);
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
