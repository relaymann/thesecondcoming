package dev.secondcoming.forgotten;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.Wall;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Random;

public final class ForgottenLandStructureGenerator implements Listener {
    private final JavaPlugin plugin;
    private final ForgottenLandService dimension;
    private final ForgottenLandGenerationProtection protection;

    public ForgottenLandStructureGenerator(JavaPlugin plugin, ForgottenLandService dimension, ForgottenLandGenerationProtection protection) {
        this.plugin = plugin;
        this.dimension = dimension;
        this.protection = protection;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk() || !dimension.isForgottenLand(event.getWorld())
            || !plugin.getConfig().getBoolean("forgotten-land.structures.enabled", true)) {
            return;
        }
        World world = event.getWorld();
        int chunkX = event.getChunk().getX();
        int chunkZ = event.getChunk().getZ();
        if (plugin.getConfig().getBoolean("forgotten-land.structures.landmarks.enabled", true)
            && nearLandmarkCandidate(world.getSeed(), chunkX, chunkZ)) {
            return;
        }

        Candidate small = candidate(world.getSeed(), chunkX, chunkZ,
            Math.max(8, plugin.getConfig().getInt("forgotten-land.structures.small.region-size-chunks", 48)),
            plugin.getConfig().getDouble("forgotten-land.structures.small.region-chance", 0.18), 0x4F1BBCDC);
        if (small.matches()) {
            build(world, chunkX, chunkZ, small.random(), false);
            return;
        }

    }

    private boolean nearLandmarkCandidate(long seed, int chunkX, int chunkZ) {
        int regionSize = Math.max(32, plugin.getConfig().getInt("forgotten-land.structures.landmarks.region-size-chunks", 128));
        int regionX = Math.floorDiv(chunkX, regionSize);
        int regionZ = Math.floorDiv(chunkZ, regionSize);
        for (int rx = regionX - 1; rx <= regionX + 1; rx++) {
            for (int rz = regionZ - 1; rz <= regionZ + 1; rz++) {
                Random region = new Random(mix(seed, rx, rz, 0x2C9277B5L));
                int anchorX = rx * regionSize + region.nextInt(regionSize);
                int anchorZ = rz * regionSize + region.nextInt(regionSize);
                if (region.nextDouble() < plugin.getConfig().getDouble("forgotten-land.structures.landmarks.region-chance", 0.52)
                    && Math.abs(chunkX - anchorX) <= 2
                    && Math.abs(chunkZ - anchorZ) <= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private Candidate candidate(long seed, int chunkX, int chunkZ, int regionSize, double chance, long salt) {
        int regionX = Math.floorDiv(chunkX, regionSize);
        int regionZ = Math.floorDiv(chunkZ, regionSize);
        Random region = new Random(mix(seed, regionX, regionZ, salt));
        int anchorX = regionX * regionSize + region.nextInt(regionSize);
        int anchorZ = regionZ * regionSize + region.nextInt(regionSize);
        boolean selected = region.nextDouble() < chance;
        return new Candidate(selected && anchorX == chunkX && anchorZ == chunkZ,
            new Random(mix(seed, chunkX, chunkZ, salt ^ 0x7A4D3C21L)));
    }

    private void build(World world, int chunkX, int chunkZ, Random random, boolean landmark) {
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        int surfaceY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        int y = surfaceY + 1;
        int radius = landmark ? 6 : 5;
        if (!isNaturalAndClear(world, x, y, z, radius, landmark ? 16 : 18)
            || !protection.claim(world, x - radius - 1, x + radius + 1, z - radius - 1, z + radius + 1)) {
            return;
        }

        int type = landmark ? random.nextInt(3) : random.nextInt(11);
        switch (type) {
            case 0 -> buildHouse(world, x, y, z, random, landmark);
            case 1 -> buildWatchtower(world, x, y, z, random, landmark);
            case 2 -> buildChapel(world, x, y, z, random);
            case 3 -> buildFarm(world, x, y, z, random);
            case 4 -> buildCourtyard(world, x, y, z, random);
            case 5 -> buildGraveyard(world, x, y, z, random);
            case 6 -> buildMarket(world, x, y, z, random);
            case 7 -> buildInn(world, x, y, z, random);
            case 8 -> buildSanctuary(world, x, y, z, random);
            case 9 -> buildMineEntrance(world, x, y, z, random);
            default -> buildMonument(world, x, y, z, random);
        }
    }

    private boolean isNaturalAndClear(World world, int x, int y, int z, int radius, int height) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                Material ground = world.getBlockAt(x + dx, y - 1, z + dz).getType();
                if (ground != Material.GRASS_BLOCK && ground != Material.DIRT) {
                    return false;
                }
                for (int dy = 0; dy < height; dy++) {
                    Material existing = world.getBlockAt(x + dx, y + dy, z + dz).getType();
                    if (existing != Material.AIR && existing != Material.LIGHT) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void buildHouse(World world, int x, int y, int z, Random random, boolean large) {
        int halfWidth = large ? 5 : 3;
        int halfDepth = large ? 5 : 4;
        Material[] walls = {Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.STONE_BRICKS};
        Material wall = walls[random.nextInt(walls.length)];
        Material floor = random.nextBoolean() ? Material.OAK_PLANKS : Material.SPRUCE_PLANKS;
        fill(world, x - halfWidth, y - 1, z - halfDepth, x + halfWidth, y - 1, z + halfDepth, floor);

        for (int level = 0; level < 4; level++) {
            for (int dx = -halfWidth; dx <= halfWidth; dx++) {
                for (int dz = -halfDepth; dz <= halfDepth; dz++) {
                    if (Math.abs(dx) != halfWidth && Math.abs(dz) != halfDepth) {
                        continue;
                    }
                    if (level == 0 && dx == 0 && dz == halfDepth) {
                        continue;
                    }
                    if (level == 1 && (Math.abs(dx) == halfWidth && dz == 0)) {
                        world.getBlockAt(x + dx, y + level, z + dz).setType(Material.GLASS_PANE, false);
                    } else {
                        world.getBlockAt(x + dx, y + level, z + dz).setType(wall, false);
                    }
                }
            }
        }

        placeDoor(world, x, y, z + halfDepth, Material.OAK_DOOR);
        for (int dx = -halfWidth - 1; dx <= halfWidth + 1; dx++) {
            for (int dz = -halfDepth - 1; dz <= halfDepth + 1; dz++) {
                if (Math.abs(dx) == halfWidth + 1 || Math.abs(dz) == halfDepth + 1) {
                    world.getBlockAt(x + dx, y + 4, z + dz).setType(
                        random.nextBoolean() ? Material.SPRUCE_STAIRS : Material.DARK_OAK_STAIRS, false);
                }
            }
        }
        world.getBlockAt(x - 1, y, z - 1).setType(Material.FURNACE, false);
        world.getBlockAt(x + 1, y, z - 1).setType(Material.CRAFTING_TABLE, false);
        world.getBlockAt(x - 1, y, z + 1).setType(Material.BARREL, false);
        placeBed(world, x + 1, y, z + 1);
    }

    private void buildWatchtower(World world, int x, int y, int z, Random random, boolean landmark) {
        int height = landmark ? 13 : 9;
        for (int level = 0; level < height; level++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        world.getBlockAt(x + dx, y + level, z + dz).setType(
                            level < 3 ? Material.STONE_BRICKS : Material.STRIPPED_SPRUCE_LOG, false);
                    }
                }
            }
            if (level == 3 || level == 6 || level == 9) {
                fill(world, x - 1, y + level, z - 1, x + 1, y + level, z + 1, Material.SPRUCE_PLANKS);
            }
        }
        fill(world, x - 3, y + height, z - 3, x + 3, y + height, z + 3, Material.SPRUCE_SLAB);
        for (int level = 0; level < height; level++) {
            world.getBlockAt(x, y + level, z - 1).setType(Material.STRIPPED_SPRUCE_LOG, false);
            BlockData ladder = Material.LADDER.createBlockData();
            if (ladder instanceof Directional directional) {
                directional.setFacing(BlockFace.SOUTH);
            }
            world.getBlockAt(x, y + level, z).setBlockData(ladder, false);
        }
        world.getBlockAt(x, y, z + 2).setType(Material.AIR, false);
        world.getBlockAt(x, y + 1, z + 2).setType(Material.AIR, false);
    }

    private void buildChapel(World world, int x, int y, int z, Random random) {
        int half = 6;
        fill(world, x - half, y - 1, z - half, x + half, y - 1, z + half, Material.STONE_BRICKS);
        for (int level = 0; level < 6; level++) {
            for (int offset = -half; offset <= half; offset++) {
                if (!(level < 3 && offset == 0)) {
                    world.getBlockAt(x + offset, y + level, z - half).setType(Material.MOSSY_STONE_BRICKS, false);
                    world.getBlockAt(x + offset, y + level, z + half).setType(Material.STONE_BRICKS, false);
                    world.getBlockAt(x - half, y + level, z + offset).setType(Material.CRACKED_STONE_BRICKS, false);
                    world.getBlockAt(x + half, y + level, z + offset).setType(Material.STONE_BRICKS, false);
                }
            }
        }
        for (int dx : new int[]{-4, 4}) {
            for (int dz : new int[]{-4, 4}) {
                for (int level = 0; level < 7; level++) {
                    world.getBlockAt(x + dx, y + level, z + dz).setType(Material.STONE_BRICKS, false);
                }
            }
        }
        for (int dx = -half; dx <= half; dx++) {
            world.getBlockAt(x + dx, y + 6, z).setType(Material.STONE_BRICK_SLAB, false);
        }
        world.getBlockAt(x, y, z + half).setType(Material.AIR, false);
        world.getBlockAt(x, y + 1, z + half).setType(Material.AIR, false);
        fill(world, x - 1, y, z - 4, x + 1, y, z - 3, Material.POLISHED_DIORITE);
        world.getBlockAt(x, y + 1, z - 4).setType(Material.CANDLE, false);
        world.getBlockAt(x - 3, y, z).setType(Material.OAK_STAIRS, false);
        world.getBlockAt(x + 3, y, z).setType(Material.OAK_STAIRS, false);
    }

    private void buildFarm(World world, int x, int y, int z, Random random) {
        for (int row = -4; row <= 4; row += 2) {
            for (int offset = -5; offset <= 5; offset++) {
                Block soil = world.getBlockAt(x + offset, y - 1, z + row);
                soil.setType(Material.FARMLAND, false);
                world.getBlockAt(x + offset, y, z + row).setType(
                    random.nextInt(4) == 0 ? Material.CARROTS : Material.WHEAT, false);
            }
        }
        for (int offset = -5; offset <= 5; offset++) {
            world.getBlockAt(x + offset, y - 1, z + 1).setType(Material.WATER, false);
        }
        int barnX = x;
        int barnZ = z - 5;
        fill(world, barnX - 3, y - 1, barnZ - 2, barnX + 3, y - 1, barnZ + 2, Material.SPRUCE_PLANKS);
        for (int level = 0; level < 3; level++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 3 || Math.abs(dz) == 2) {
                        world.getBlockAt(barnX + dx, y + level, barnZ + dz)
                            .setType(level == 0 ? Material.STRIPPED_OAK_LOG : Material.SPRUCE_PLANKS, false);
                    }
                }
            }
        }
        fill(world, barnX - 4, y + 3, barnZ - 3, barnX + 4, y + 3, barnZ + 3, Material.SPRUCE_STAIRS);
        world.getBlockAt(barnX, y, barnZ + 2).setType(Material.AIR, false);
        world.getBlockAt(barnX, y + 1, barnZ + 2).setType(Material.AIR, false);
    }

    private void buildCourtyard(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS};
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (Math.abs(dx) == 5 || Math.abs(dz) == 5) {
                    if (random.nextDouble() > 0.2) {
                        world.getBlockAt(x + dx, y - 1, z + dz).setType(stone[random.nextInt(stone.length)], false);
                    }
                }
            }
        }
        for (int[] corner : new int[][]{{-5, -5}, {-5, 5}, {5, -5}, {5, 5}}) {
            int height = 2 + random.nextInt(4);
            for (int level = 0; level < height; level++) {
                world.getBlockAt(x + corner[0], y + level, z + corner[1])
                    .setType(stone[random.nextInt(stone.length)], false);
            }
        }
        fill(world, x - 1, y - 1, z - 1, x + 1, y - 1, z + 1, Material.MOSS_BLOCK);
        world.getBlockAt(x, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
        world.getBlockAt(x, y + 1, z).setType(Material.LANTERN, false);
    }

    private void buildGraveyard(World world, int x, int y, int z, Random random) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (Math.abs(dx) == 5 || Math.abs(dz) == 5) {
                    world.getBlockAt(x + dx, y - 1, z + dz).setType(Material.MOSSY_COBBLESTONE, false);
                    if (random.nextDouble() > 0.25) {
                        world.getBlockAt(x + dx, y, z + dz).setType(Material.COBBLESTONE_WALL, false);
                    }
                }
            }
        }
        for (int row = -3; row <= 3; row += 3) {
            for (int col = -3; col <= 3; col += 3) {
                int height = 1 + random.nextInt(3);
                for (int level = 0; level < height; level++) {
                    world.getBlockAt(x + col, y + level, z + row)
                        .setType(random.nextBoolean() ? Material.MOSSY_STONE_BRICKS : Material.COBBLESTONE, false);
                }
                world.getBlockAt(x + col, y + height, z + row).setType(Material.STONE_BRICK_SLAB, false);
            }
        }
        fill(world, x - 2, y - 1, z - 5, x + 2, y - 1, z - 4, Material.STONE_BRICKS);
        world.getBlockAt(x, y, z - 4).setType(Material.STONE_BRICK_STAIRS, false);
        world.getBlockAt(x, y + 1, z - 4).setType(Material.AIR, false);
        world.getBlockAt(x, y, z).setType(Material.MOSSY_COBBLESTONE, false);
    }

    private void buildMarket(World world, int x, int y, int z, Random random) {
        fill(world, x - 6, y - 1, z - 6, x + 6, y - 1, z + 6, Material.COBBLESTONE);
        for (int side : new int[]{-4, 4}) {
            for (int offset : new int[]{-4, 0, 4}) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (Math.abs(dx) == 1 || Math.abs(dz) == 1) {
                            world.getBlockAt(x + side + dx, y, z + offset + dz).setType(Material.OAK_FENCE, false);
                        }
                    }
                }
                world.getBlockAt(x + side, y + 2, z + offset).setType(
                    random.nextBoolean() ? Material.WHITE_WOOL : Material.YELLOW_WOOL, false);
                world.getBlockAt(x + side, y, z + offset).setType(Material.BARREL, false);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getBlockAt(x + dx, y - 1, z + dz).setType(Material.STONE_BRICKS, false);
            }
        }
        world.getBlockAt(x, y, z).setType(Material.WATER, false);
        world.getBlockAt(x, y + 1, z).setType(Material.LANTERN, false);
    }

    private void buildInn(World world, int x, int y, int z, Random random) {
        int half = 4;
        fill(world, x - half, y - 1, z - half, x + half, y - 1, z + half, Material.SPRUCE_PLANKS);
        for (int level = 0; level <= 5; level++) {
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    if (Math.abs(dx) == half || Math.abs(dz) == half) {
                        if (level == 0 && dx == 0 && dz == half) {
                            continue;
                        }
                        if (level == 2 && Math.abs(dx) == half && dz == 0) {
                            world.getBlockAt(x + dx, y + level, z + dz).setType(Material.GLASS_PANE, false);
                        } else {
                            world.getBlockAt(x + dx, y + level, z + dz).setType(
                                level == 5 ? Material.DARK_OAK_PLANKS : Material.STRIPPED_SPRUCE_LOG, false);
                        }
                    }
                }
            }
        }
        fill(world, x - 3, y + 2, z - 3, x + 3, y + 2, z + 3, Material.AIR);
        fill(world, x - 3, y + 3, z - 3, x + 3, y + 3, z + 3, Material.SPRUCE_PLANKS);
        fill(world, x - 3, y + 4, z - 3, x + 3, y + 4, z + 3, Material.AIR);
        placeDoor(world, x, y, z + half, Material.OAK_DOOR);
        world.getBlockAt(x - 2, y, z - 2).setType(Material.BARREL, false);
        world.getBlockAt(x + 2, y, z - 2).setType(Material.CRAFTING_TABLE, false);
        placeBed(world, x - 2, y + 3, z + 1);
        placeBed(world, x + 2, y + 3, z + 1);
        world.getBlockAt(x, y + 3, z - 1).setType(Material.LANTERN, false);
    }

    private void buildSanctuary(World world, int x, int y, int z, Random random) {
        fill(world, x - 5, y - 1, z - 5, x + 5, y - 1, z + 5, Material.POLISHED_DIORITE);
        for (int angle = 0; angle < 8; angle++) {
            double radians = Math.PI * angle / 4.0;
            int px = x + (int) Math.round(Math.cos(radians) * 5);
            int pz = z + (int) Math.round(Math.sin(radians) * 5);
            for (int level = 0; level < 5; level++) {
                world.getBlockAt(px, y + level, pz).setType(Material.QUARTZ_PILLAR, false);
            }
            world.getBlockAt(px, y + 5, pz).setType(Material.QUARTZ_SLAB, false);
        }
        fill(world, x - 2, y - 1, z - 2, x + 2, y - 1, z + 2, Material.SMOOTH_QUARTZ);
        world.getBlockAt(x, y, z).setType(Material.CHISELED_QUARTZ_BLOCK, false);
        world.getBlockAt(x, y + 1, z).setType(Material.SEA_LANTERN, false);
        for (int side : new int[]{-2, 2}) {
            world.getBlockAt(x + side, y, z).setType(Material.QUARTZ_STAIRS, false);
            world.getBlockAt(x, y, z + side).setType(Material.QUARTZ_STAIRS, false);
        }
    }

    private void buildMineEntrance(World world, int x, int y, int z, Random random) {
        fill(world, x - 4, y - 1, z - 4, x + 4, y - 1, z + 4, Material.COARSE_DIRT);
        for (int side : new int[]{-2, 2}) {
            for (int level = 0; level < 5; level++) {
                world.getBlockAt(x + side, y + level, z - 3).setType(Material.STRIPPED_OAK_LOG, false);
                world.getBlockAt(x + side, y + level, z + 3).setType(Material.STRIPPED_OAK_LOG, false);
            }
        }
        for (int offset = -2; offset <= 2; offset++) {
            world.getBlockAt(x + offset, y + 4, z - 3).setType(Material.OAK_PLANKS, false);
            world.getBlockAt(x + offset, y + 4, z + 3).setType(Material.OAK_PLANKS, false);
        }
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                world.getBlockAt(x + dx, y, z + dz).setType(Material.AIR, false);
                world.getBlockAt(x + dx, y - 1, z + dz).setType(Material.COBBLESTONE, false);
            }
        }
        world.getBlockAt(x, y, z - 2).setType(Material.RAIL, false);
        world.getBlockAt(x, y, z - 1).setType(Material.RAIL, false);
        world.getBlockAt(x, y, z).setType(Material.RAIL, false);
        world.getBlockAt(x - 3, y, z + 2).setType(Material.CHEST, false);
    }

    private void buildMonument(World world, int x, int y, int z, Random random) {
        fill(world, x - 4, y - 1, z - 4, x + 4, y - 1, z + 4, Material.MOSSY_STONE_BRICKS);
        for (int level = 0; level < 9; level++) {
            int radius = Math.max(1, 4 - level / 2);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) == radius || Math.abs(dz) == radius) {
                        world.getBlockAt(x + dx, y + level, z + dz).setType(
                            random.nextBoolean() ? Material.STONE_BRICKS : Material.CRACKED_STONE_BRICKS, false);
                    }
                }
            }
        }
        fill(world, x - 2, y + 9, z - 2, x + 2, y + 9, z + 2, Material.CHISELED_STONE_BRICKS);
        pillar(world, x, y + 10, z, 5, Material.QUARTZ_PILLAR);
        world.getBlockAt(x, y + 15, z).setType(Material.SEA_LANTERN, false);
        for (int side : new int[]{-3, 3}) {
            world.getBlockAt(x + side, y, z).setType(Material.STONE_BRICK_STAIRS, false);
            world.getBlockAt(x, y, z + side).setType(Material.STONE_BRICK_STAIRS, false);
        }
    }

    private void buildWellAndRuins(World world, int x, int y, int z, Random random) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    world.getBlockAt(x + dx, y - 1, z + dz).setType(Material.MOSSY_COBBLESTONE, false);
                }
            }
        }
        for (int[] corner : new int[][]{{-2, -2}, {-2, 2}, {2, -2}, {2, 2}}) {
            world.getBlockAt(x + corner[0], y, z + corner[1]).setType(Material.COBBLESTONE_WALL, false);
        }
        world.getBlockAt(x, y - 1, z).setType(Material.WATER, false);
        world.getBlockAt(x - 5, y - 1, z - 4).setType(Material.MOSSY_STONE_BRICKS, false);
        world.getBlockAt(x - 5, y, z - 4).setType(Material.MOSSY_STONE_BRICK_WALL, false);
        world.getBlockAt(x + 5, y - 1, z + 4).setType(Material.CRACKED_STONE_BRICKS, false);
        world.getBlockAt(x + 5, y, z + 4).setType(Material.STONE_BRICK_WALL, false);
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

    private void placeDoor(World world, int x, int y, int z, Material material) {
        org.bukkit.block.data.type.Door lower =
            (org.bukkit.block.data.type.Door) material.createBlockData();
        lower.setHalf(org.bukkit.block.data.Bisected.Half.BOTTOM);
        world.getBlockAt(x, y, z).setBlockData(lower, false);
        org.bukkit.block.data.type.Door upper =
            (org.bukkit.block.data.type.Door) lower.clone();
        upper.setHalf(org.bukkit.block.data.Bisected.Half.TOP);
        world.getBlockAt(x, y + 1, z).setBlockData(upper, false);
    }

    private void pillar(World world, int x, int y, int z, int height, Material material) {
        for (int level = 0; level < height; level++) {
            world.getBlockAt(x, y + level, z).setType(material, false);
        }
    }

    private void fill(World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Material material) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    world.getBlockAt(x, y, z).setType(material, false);
                }
            }
        }
    }

    private long mix(long seed, int x, int z, long salt) {
        long value = seed ^ ((long) x * 341873128712L) ^ ((long) z * 132897987541L) ^ salt;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    private record Candidate(boolean matches, Random random) {
    }
}
