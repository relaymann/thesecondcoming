package dev.secondcoming.forgotten;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

public final class ForgottenLandChunkGenerator extends ChunkGenerator {
    private static final int SURFACE_Y = 63;

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    @Override
    public void generateNoise(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, ChunkData data) {
        int min = data.getMinHeight();
        int max = data.getMaxHeight();
        int bedrockY = min;
        if (bedrockY < max) {
            data.setRegion(0, bedrockY, 0, 16, bedrockY + 1, 16, Material.BEDROCK);
        }

        int stoneBottom = Math.max(min, bedrockY + 1);
        int stoneTop = Math.min(SURFACE_Y - 3, max - 1);
        if (stoneBottom <= stoneTop) {
            data.setRegion(0, stoneBottom, 0, 16, stoneTop + 1, 16, Material.STONE);
        }

        int dirtBottom = Math.max(min, SURFACE_Y - 2);
        int dirtTop = Math.min(SURFACE_Y, max - 1);
        if (dirtBottom <= dirtTop) {
            data.setRegion(0, dirtBottom, 0, 16, dirtTop + 1, 16, Material.DIRT);
        }

        if (SURFACE_Y + 1 < max && SURFACE_Y >= min) {
            data.setRegion(0, SURFACE_Y, 0, 16, SURFACE_Y + 1, 16, Material.GRASS_BLOCK);
        }

        generateUndergroundDiscovery(worldInfo, chunkX, chunkZ, data);
    }

    private void generateUndergroundDiscovery(WorldInfo worldInfo, int chunkX, int chunkZ, ChunkData data) {
        if (data.getMinHeight() > -25 || data.getMaxHeight() <= SURFACE_Y + 1) {
            return;
        }
        long seed = worldInfo.getSeed()
            ^ ((long) chunkX * 341873128712L)
            ^ ((long) chunkZ * 132897987541L)
            ^ 0x6A09E667F3BCC909L;
        Random random = new Random(seed);
        if (random.nextInt(6500) != 0) {
            return;
        }

        int variant = random.nextInt(3);
        int minY = -24;
        int maxY = -14;
        data.setRegion(3, minY, 3, 13, minY + 1, 13, Material.MOSSY_STONE_BRICKS);
        data.setRegion(3, maxY, 3, 13, maxY + 1, 13, Material.STONE_BRICKS);
        data.setRegion(3, minY + 1, 3, 4, maxY, 13, Material.MOSSY_STONE_BRICKS);
        data.setRegion(12, minY + 1, 3, 13, maxY, 13, Material.STONE_BRICKS);
        data.setRegion(4, minY + 1, 3, 12, maxY, 4, Material.CRACKED_STONE_BRICKS);
        data.setRegion(4, minY + 1, 12, 12, maxY, 13, Material.MOSSY_STONE_BRICKS);
        data.setRegion(4, minY + 1, 4, 12, maxY, 12, Material.AIR);
        data.setRegion(3, minY + 1, 3, 4, maxY, 4, Material.AIR);

        if (variant == 0) {
            data.setBlock(6, minY + 1, 7, Material.COBBLESTONE);
            data.setBlock(9, minY + 1, 7, Material.COBBLESTONE);
            data.setBlock(6, minY + 2, 7, Material.MOSSY_COBBLESTONE);
            data.setBlock(9, minY + 2, 7, Material.MOSSY_COBBLESTONE);
            data.setBlock(7, minY + 1, 10, Material.CHISELED_STONE_BRICKS);
        } else if (variant == 1) {
            data.setRegion(5, minY + 1, 5, 6, minY + 4, 11, Material.BOOKSHELF);
            data.setRegion(10, minY + 1, 5, 11, minY + 4, 11, Material.BOOKSHELF);
            data.setBlock(8, minY + 1, 8, Material.LECTERN);
            data.setBlock(8, minY + 2, 8, Material.CANDLE);
        } else {
            data.setRegion(5, minY + 1, 5, 6, minY + 3, 12, Material.IRON_BARS);
            data.setRegion(10, minY + 1, 5, 11, minY + 3, 12, Material.IRON_BARS);
            data.setBlock(8, minY + 1, 8, Material.CAULDRON);
            data.setBlock(8, minY + 1, 10, Material.CHAIN);
        }

        data.setRegion(3, -13, 3, 4, SURFACE_Y, 4, Material.AIR);
        data.setRegion(4, -13, 3, 5, SURFACE_Y, 4, Material.STONE_BRICKS);
        for (int y = -13; y < SURFACE_Y; y++) {
            org.bukkit.block.data.type.Ladder ladder = (org.bukkit.block.data.type.Ladder)
                org.bukkit.Bukkit.createBlockData(Material.LADDER);
            ladder.setFacing(org.bukkit.block.BlockFace.EAST);
            data.setBlock(3, y, 3, ladder);
        }
        data.setBlock(3, SURFACE_Y, 3, Material.OAK_TRAPDOOR);
        data.setBlock(2, SURFACE_Y, 3, Material.MOSSY_STONE_BRICKS);
        data.setBlock(4, SURFACE_Y, 3, Material.MOSSY_STONE_BRICKS);
        data.setBlock(3, SURFACE_Y, 2, Material.MOSSY_STONE_BRICKS);
        data.setBlock(3, SURFACE_Y, 4, Material.MOSSY_STONE_BRICKS);
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, SURFACE_Y + 1.0, 0.5);
    }
}
