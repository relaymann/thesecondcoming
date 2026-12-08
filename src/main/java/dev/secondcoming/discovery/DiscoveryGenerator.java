package dev.secondcoming.discovery;

import dev.secondcoming.forgotten.ForgottenLandService;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public final class DiscoveryGenerator implements Listener {
    private static final Set<Material> NATURAL_GROUND = Set.of(
        Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
        Material.PODZOL, Material.MOSS_BLOCK, Material.SAND, Material.RED_SAND
    );

    private static final List<Artifact> ARTIFACTS = List.of(
        new Artifact("A Copy With No Date", List.of(
            "The keeper insists this was copied from the first account. The first account names no keeper.",
            "The messengers arrived before the doors were opened. Their names were written down afterward.",
            "One line has been scraped away so carefully that the paper is thinner there."
        )),
        new Artifact("On the White Figure", List.of(
            "It stood where the light ended. No shadow followed it.",
            "The witness called it merciful. The next page records that the witness would no longer speak.",
            "A later hand has added: do not mistake the face for the name."
        )),
        new Artifact("A Fragment of the Register", List.of(
            "Those admitted: seven. Those sent away: seven. Those remembered: six.",
            "The seventh entry appears in every copy, but never in the same place.",
            "The margin reads: we were told not to count again."
        )),
        new Artifact("The Unfinished Homily", List.of(
            "If the voice asks for your certainty, ask why it fears your doubt.",
            "A true name was spoken once beneath the earth. The congregation disagreed on who answered.",
            "This page ends in the middle of a sentence. The ink is dry."
        )),
        new Artifact("Notes from the Lower Chapel", List.of(
            "The eastern wall is older than the foundation beneath it.",
            "There are marks on the inside of the sealed door. None are on the outside.",
            "The architect's plan shows no door here."
        )),
        new Artifact("A Letter Never Sent", List.of(
            "You said the white one would know us. It knew our names before we gave them.",
            "I heard the same promise from the other side of the hill. The voice was identical.",
            "If you find this, do not assume the writer escaped."
        )),
        new Artifact("The Names of the Messengers", List.of(
            "The old list names Michael first. The newer list places him last.",
            "A third copy has a space where the name should be. The scribe insists it was always blank.",
            "No two copies agree on who carried the warning."
        )),
        new Artifact("A Witness at the Garden Wall", List.of(
            "The gate was closed before the exile. I remember because I was standing outside it.",
            "The gardener says there was never a gate.",
            "Both accounts bear the same seal."
        )),
        new Artifact("The Second Covenant", List.of(
            "The promise was made to the living. The signature belongs to someone not yet born.",
            "The witness denies being present. His mark is on every surviving copy.",
            "A note in the binding says: this is not the first version."
        )),
        new Artifact("An Account of the Accuser", List.of(
            "He was called an enemy in the sermon and an advocate in the record.",
            "The judge's seat was empty. The verdict was already written.",
            "The final line has been copied in a different hand: who appointed the judge?"
        )),
        new Artifact("The Unnumbered Psalm", List.of(
            "We sang toward the light. Something answered from behind the altar.",
            "The cantor stopped at the same word in every performance.",
            "The congregation remembers a different ending."
        )),
        new Artifact("A Diagram of the Heavens", List.of(
            "The upper chamber is drawn with seven doors. The key has eight teeth.",
            "The architect's notes insist that one door was added after the building was sealed.",
            "The diagram is older than the building."
        )),
        new Artifact("The Empty Place in the Choir", List.of(
            "The oldest hymn leaves a pause between the sixth and eighth names.",
            "The copyist says the seventh name was forbidden. The cantor says it was never given.",
            "A later version fills the silence with a name found nowhere else."
        )),
        new Artifact("A Record of the First Voice", List.of(
            "The witness remembers a voice before there was a sky to carry it.",
            "The second witness says the voice came from above. The third says it came from the sealed room.",
            "All three accounts bear the same handwriting."
        )),
        new Artifact("The White King's Mercy", List.of(
            "The figure offered to return everything that had been taken.",
            "The village accepted. The list of what was returned contains one additional name.",
            "No surviving copy agrees on who that name belonged to."
        )),
        new Artifact("The Unfinished Genealogy", List.of(
            "A line has been added between the messenger and the fallen.",
            "The ink is older than the page. The page is older than the book.",
            "The final entry is written in the reader's hand."
        ))
    );

    private final JavaPlugin plugin;

    public DiscoveryGenerator(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk() || event.getWorld().getName().equals(ForgottenLandService.WORLD_NAME)
            || !plugin.getConfig().getBoolean("discoveries.structures.enabled", true)) {
            return;
        }

        Chunk chunk = event.getChunk();
        if (!isCandidate(chunk)) {
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> generateIfSuitable(chunk));
    }

    private boolean isCandidate(Chunk chunk) {
        World world = chunk.getWorld();
        long seed = world.getSeed();
        long mixed = seed
            ^ ((long) chunk.getX() * 341873128712L)
            ^ ((long) chunk.getZ() * 132897987541L);
        Random random = new Random(mixed);
        int denominator = Math.max(1, plugin.getConfig().getInt("discoveries.structures.chunks-per-structure", 2200));
        return random.nextInt(denominator) == 0;
    }

    private void generateIfSuitable(Chunk chunk) {
        World world = chunk.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL
            || !world.isChunkLoaded(chunk.getX(), chunk.getZ())) {
            return;
        }

        int x = (chunk.getX() << 4) + 8;
        int z = (chunk.getZ() << 4) + 8;
        int minimumDistance = Math.max(0, plugin.getConfig().getInt("discoveries.structures.minimum-distance-from-spawn", 384));
        Location spawn = world.getSpawnLocation();
        if (spawn.distanceSquared(new Location(world, x, spawn.getY(), z)) < (double) minimumDistance * minimumDistance) {
            return;
        }

        String biome = world.getBiome(x, world.getHighestBlockYAt(x, z), z).getKey().getKey().toLowerCase(Locale.ROOT);
        List<String> allowed = plugin.getConfig().getStringList("discoveries.structures.allowed-biomes");
        if (!allowed.isEmpty() && !allowed.contains(biome)) {
            return;
        }

        int surfaceY = world.getHighestBlockYAt(x, z);
        int baseY = surfaceY + 1;
        if (baseY <= world.getMinHeight() + 2 || baseY >= world.getMaxHeight() - 8) {
            return;
        }

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                int cornerY = world.getHighestBlockYAt(x + dx, z + dz);
                minY = Math.min(minY, cornerY);
                maxY = Math.max(maxY, cornerY);
                Material ground = world.getBlockAt(x + dx, cornerY, z + dz).getType();
                if (!NATURAL_GROUND.contains(ground)) {
                    return;
                }
            }
        }

        if (maxY - minY > 2 || !isAreaClear(world, x, baseY, z)) {
            return;
        }

        long seed = world.getSeed() ^ ((long) chunk.getX() << 32) ^ chunk.getZ();
        Random random = new Random(seed);
        buildRuin(world, x, baseY, z, random);
    }

    private boolean isAreaClear(World world, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                Block ground = world.getBlockAt(x + dx, y - 1, z + dz);
                if (!NATURAL_GROUND.contains(ground.getType())) {
                    return false;
                }
                for (int dy = 0; dy <= 4; dy++) {
                    Block block = world.getBlockAt(x + dx, y + dy, z + dz);
                    if (!block.isPassable()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void buildRuin(World world, int x, int y, int z, Random random) {
        int variant = random.nextInt(3);
        if (variant == 0) {
            buildEnclosure(world, x, y, z, random);
        } else if (variant == 1) {
            buildBrokenArch(world, x, y, z, random);
        } else {
            buildFoundation(world, x, y, z, random);
        }

        double artifactChance = Math.max(0.0, Math.min(1.0,
            plugin.getConfig().getDouble("discoveries.structures.artifact-chance", 0.62)));
        if (random.nextDouble() < artifactChance) {
            int chestX = x + (random.nextBoolean() ? 1 : -1);
            int chestZ = z + (random.nextBoolean() ? 1 : -1);
            Block chestBlock = world.getBlockAt(chestX, y, chestZ);
            chestBlock.setType(Material.CHEST, false);
            if (chestBlock.getState() instanceof Chest chest) {
                chest.getBlockInventory().addItem(createArtifact(random));
                chest.update(true, false);
            }
        }
    }

    private void buildEnclosure(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS};
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if ((Math.abs(dx) == 3 || Math.abs(dz) == 3) && random.nextDouble() >= 0.18) {
                    world.getBlockAt(x + dx, y, z + dz).setType(stone[random.nextInt(stone.length)], false);
                }
            }
        }
        world.getBlockAt(x, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
        world.getBlockAt(x, y + 1, z).setType(Material.POLISHED_BLACKSTONE, false);
        placeBrokenPillars(world, x, y, z);
    }

    private void buildBrokenArch(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS};
        for (int offset = -2; offset <= 2; offset++) {
            world.getBlockAt(x + offset, y, z - 2).setType(stone[random.nextInt(stone.length)], false);
            world.getBlockAt(x + offset, y, z + 2).setType(stone[random.nextInt(stone.length)], false);
        }
        for (int height = 0; height < 3; height++) {
            world.getBlockAt(x - 2, y + height, z).setType(Material.STONE_BRICKS, false);
            if (height < 2 || random.nextBoolean()) {
                world.getBlockAt(x + 2, y + height, z).setType(Material.MOSSY_STONE_BRICKS, false);
            }
        }
        world.getBlockAt(x - 2, y + 3, z).setType(Material.STONE_BRICK_STAIRS, false);
        world.getBlockAt(x - 1, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
        placeBrokenPillars(world, x, y, z);
    }

    private void buildFoundation(World world, int x, int y, int z, Random random) {
        Material[] stone = {Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.STONE_BRICKS};
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (random.nextDouble() < 0.48) {
                    world.getBlockAt(x + dx, y, z + dz).setType(stone[random.nextInt(stone.length)], false);
                }
            }
        }
        for (int height = 0; height < 2; height++) {
            world.getBlockAt(x - 3, y + height, z - 2).setType(Material.MOSSY_STONE_BRICKS, false);
            world.getBlockAt(x - 3, y + height, z - 1).setType(Material.STONE_BRICKS, false);
            if (random.nextBoolean()) {
                world.getBlockAt(x + 3, y + height, z + 2).setType(Material.CRACKED_STONE_BRICKS, false);
            }
        }
        world.getBlockAt(x, y, z).setType(Material.CHISELED_STONE_BRICKS, false);
    }

    private void placeBrokenPillars(World world, int x, int y, int z) {
        world.getBlockAt(x - 2, y, z - 2).setType(Material.STONE_BRICK_WALL, false);
        world.getBlockAt(x + 2, y, z + 2).setType(Material.STONE_BRICK_WALL, false);
        world.getBlockAt(x - 2, y, z + 2).setType(Material.STONE_BRICK_WALL, false);
        world.getBlockAt(x + 2, y, z - 2).setType(Material.STONE_BRICK_WALL, false);
    }

    private ItemStack createArtifact(Random random) {
        Artifact artifact = ARTIFACTS.get(random.nextInt(ARTIFACTS.size()));
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        if (book.getItemMeta() instanceof BookMeta meta) {
            meta.setTitle(artifact.title());
            meta.setAuthor("Unknown");
            meta.setGeneration(BookMeta.Generation.ORIGINAL);
            List<String> pages = new ArrayList<>();
            for (String page : artifact.pages()) {
                pages.add(page);
            }
            meta.setPages(pages);
            book.setItemMeta(meta);
        }
        return book;
    }

    private record Artifact(String title, List<String> pages) {
    }
}
