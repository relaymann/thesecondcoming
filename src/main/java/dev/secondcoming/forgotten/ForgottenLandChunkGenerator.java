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
        int bedrockY = Math.max(min, 0);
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
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, SURFACE_Y + 1.0, 0.5);
    }
}
