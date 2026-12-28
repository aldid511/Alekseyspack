package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.RoadTest;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Maps for tuning world generation; op level 2, and the game stands still while they are drawn.
 * /hordemap land [radius]: the land and what stands on it, worked out from the seed without making chunks, with numbers.
 * /hordemap built [radius]: the real blocks seen from above; makes the chunks if needed.
 * Both write a picture into the game folder.
 * /hordemap drive <road or all>: on the Atlanta map, looks for a way along whole roads, block by block.
 * /hordemap rush <road> <point> <blocks> <view distance>: times how fast fresh land along a road is made.
 */
public final class MapCommand {
    private static final int STEP = 20, SEA = 63;

    private MapCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("map").executes(c -> { // for every player: the Atlanta map, as far as their pieces go
            dev.aleksey.hordes.atlanta.MapPieces.send(c.getSource().getPlayerOrException(), true);
            return 1;
        }));
        d.register(Commands.literal("hordemap").requires(s -> s.hasPermission(2))
                .then(AtlantaCommand.spawn()).then(AtlantaCommand.where()).then(AtlantaCommand.spawncheck()).then(AtlantaCommand.pieces())
                .then(Commands.literal("land").executes(c -> land(c.getSource(), 3000))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(200, 8000)).executes(c -> land(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))
                .then(Commands.literal("built").executes(c -> built(c.getSource(), 200))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(16, 500)).executes(c -> built(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))
                .then(Commands.literal("drive").then(Commands.argument("road", StringArgumentType.string()).executes(c -> drive(c.getSource(), StringArgumentType.getString(c, "road")))))
                .then(Commands.literal("rush").then(Commands.argument("road", StringArgumentType.string()).then(Commands.argument("point", IntegerArgumentType.integer(0))
                        .then(Commands.argument("blocks", IntegerArgumentType.integer(16, 2000)).then(Commands.argument("view", IntegerArgumentType.integer(1, 32)).executes(c -> rush(c.getSource(),
                                StringArgumentType.getString(c, "road"), IntegerArgumentType.getInteger(c, "point"), IntegerArgumentType.getInteger(c, "blocks"), IntegerArgumentType.getInteger(c, "view")))))))));
    }

    private static boolean noAtlanta(CommandSourceStack src) {
        if (src.getLevel().getChunkSource().getGenerator() instanceof AtlantaGenerator) return false;
        src.sendFailure(Component.literal("Only in a world of the type Atlanta"));
        return true;
    }

    private static int drive(CommandSourceStack src, String name) {
        if (noAtlanta(src)) return 0;
        int bad = 0, blocks = 0;
        for (int road : RoadTest.find(name)) {
            RoadTest.Result r = RoadTest.drive(src.getLevel(), road);
            blocks += r.length();
            bad += r.stops().size();
            report(src, "road %s: %d blocks, blocked %d times%s, steepest %.1f up in 8, at the narrowest %d lanes to choose from".formatted(r.road(), r.length(), r.stops().size(),
                    r.stops().stream().limit(8).map(s -> " (" + s[0] + ", " + s[1] + ")").collect(Collectors.joining()), r.steepest(), r.narrowest()));
        }
        report(src, "drove %d blocks, blocked %d times".formatted(blocks, bad));
        return blocks > 0 && bad == 0 ? 1 : 0;
    }

    private static int rush(CommandSourceStack src, String name, int point, int blocks, int view) {
        if (noAtlanta(src) || RoadTest.find(name).isEmpty()) return 0;
        double[] r = RoadTest.rush(src.getLevel(), RoadTest.find(name).getFirst(), point, blocks, view);
        double perBlock = (2 * view + 1) / 16.0; // new chunks for each block driven
        report(src, "made %.0f chunks in %.1f s, %.1f ms each; at view distance %d that keeps up with %.0f blocks a second".formatted(r[0], r[1], 1000 * r[1] / r[0], view, r[0] / r[1] / perBlock));
        return 1;
    }

    private record Place(String name, BoundingBox box) {}

    private static int land(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        var gen = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int n = 2 * radius / STEP, x0 = (int) src.getPosition().x - radius, z0 = (int) src.getPosition().z - radius;
        int[][] height = new int[n][n], colour = new int[n][n];
        Map<String, Integer> biomes = new ConcurrentHashMap<>();
        IntStream.range(0, n).parallel().forEach(i -> {
            for (int j = 0; j < n; j++) {
                int x = x0 + i * STEP, z = z0 + j * STEP, y = height[i][j] = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                var biome = gen.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, random.sampler());
                boolean ocean = biome.is(BiomeTags.IS_OCEAN);
                biomes.merge(biome.unwrapKey().map(k -> k.location().getPath()).orElse("?"), 1, Integer::sum);
                colour[i][j] = ocean ? 0x2F55A8 : y <= SEA ? 0x4F86D6 : biome.is(BiomeTags.IS_FOREST) ? 0x4E8A3E : biome.is(BiomeTags.IS_TAIGA) ? 0x3F7A5A
                        : biome.is(BiomeTags.IS_JUNGLE) ? 0x2F8F2A : biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_BEACH) ? 0xD9CC8C
                        : biome.is(BiomeTags.IS_SAVANNA) ? 0xA8A84E : biome.is(BiomeTags.IS_MOUNTAIN) ? 0x9A9A9A : biome.value().coldEnoughToSnow(new BlockPos(x, y, z)) ? 0xE4ECF0 : 0x86B455;
            }
        });
        List<Place> places = places(level, x0, z0, 2 * radius);

        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double light = 1 + Math.clamp((height[i][j] - height[Math.max(0, i - 1)][Math.max(0, j - 1)]) * 0.05, -0.45, 0.45) + Math.clamp((height[i][j] - 80) / 400.0, -0.1, 0.25);
                img.setRGB(i, j, shade(colour[i][j], height[i][j] <= SEA ? 1 : light));
            }
        }
        boolean[][] taken = new boolean[n][n];
        for (Place p : places) {
            int c = p.name.equals("city") ? 0xD02020 : p.name.startsWith("den") ? 0x000000 : p.name.equals("town_roadside") ? 0xFFE040 : p.name.startsWith("town") ? 0xFF8000 : 0xE030D0;
            int a0 = (p.box.minX() - x0) / STEP, a1 = (p.box.maxX() - x0) / STEP, b0 = (p.box.minZ() - z0) / STEP, b1 = (p.box.maxZ() - z0) / STEP, m = 48 / STEP;
            for (int i = Math.max(0, a0 - m); i <= Math.min(n - 1, a1 + m); i++) {
                for (int j = Math.max(0, b0 - m); j <= Math.min(n - 1, b1 + m); j++) {
                    taken[i][j] = true;
                    boolean in = i >= a0 && i <= a1 && j >= b0 && j <= b1;
                    if (in && (p.name.startsWith("den") || i == a0 || i == a1 || j == b0 || j == b1 || a1 - a0 < 5)) img.setRGB(i, j, c);
                }
            }
        }

        // plots of 3 x 3 samples, 60 blocks: how level they are, and whether a base fits there
        int plots = 0, sea = 0, level4 = 0, level8 = 0, free = 0, high = 0;
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i + 3 <= n; i += 3) {
            for (int j = 0; j + 3 <= n; j += 3) {
                int lo = 999, hi = -999, wet = 0;
                boolean used = false;
                for (int a = i; a < i + 3; a++) for (int b = j; b < j + 3; b++) {
                    int y = height[a][b];
                    lo = Math.min(lo, y);
                    hi = Math.max(hi, y);
                    if (y <= SEA) wet++;
                    used |= taken[a][b];
                    all.add(y);
                }
                plots++;
                if (wet > 4) sea++;
                if (hi >= 110) high++;
                if (wet > 0) continue;
                if (hi - lo <= 4) level4++;
                if (hi - lo <= 8) level8++;
                if (hi - lo <= 8 && !used) free++;
            }
        }
        all.sort(null);
        int k = all.size() - 1;
        report(src, "one height takes %d us, in vanilla's large biomes world %d us".formatted(cost(level, gen, random), cost(level,
                new NoiseBasedChunkGenerator(gen.getBiomeSource(), level.registryAccess().registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.LARGE_BIOMES)),
                RandomState.create(level.registryAccess().asGetterLookup(), NoiseGeneratorSettings.LARGE_BIOMES, level.getSeed()))));
        report(src, "land %d x %d: mostly water %d%%, reaching 110 or more %d%%, dry within 4 blocks %d%%, within 8 blocks %d%%, that and nothing within 48 blocks %d%% (plots of 60 blocks)"
                .formatted(2 * radius, 2 * radius, 100 * sea / plots, 100 * high / plots, 100 * level4 / plots, 100 * level8 / plots, 100 * free / plots));
        report(src, "heights 5/25/50/75/95/99%%: %d %d %d %d %d %d".formatted(all.get(k / 20), all.get(k / 4), all.get(k / 2), all.get(k * 3 / 4), all.get(k * 19 / 20), all.get(k * 99 / 100)));
        report(src, "biomes: " + biomes.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> e.getKey() + " " + Math.round(1000.0 * e.getValue() / n / n) / 10.0).collect(Collectors.joining(", ")));
        Map<String, Integer> count = new TreeMap<>();
        for (Place p : places) count.merge(p.name.startsWith("landmark") ? "landmark" : p.name, 1, Integer::sum);
        report(src, "places: " + count);
        report(src, "towers: " + places.stream().filter(p -> p.name.startsWith("den")).map(p -> p.box.getCenter().toShortString()).toList());
        return save(src, img, "hordemap-land.png");
    }

    /** Microseconds per height lookup, which is what structures do to find good ground. */
    private static long cost(ServerLevel level, ChunkGenerator gen, RandomState random) {
        long start = 0;
        for (int i = -300; i < 600; i++) {
            if (i == 0) start = System.nanoTime();
            gen.getBaseHeight(i * 37, i * 53, Heightmap.Types.WORLD_SURFACE_WG, level, random);
        }
        return (System.nanoTime() - start) / 600_000;
    }

    /** Our structures that start in the area; only their first generation step runs. */
    private static List<Place> places(ServerLevel level, int x0, int z0, int size) {
        var state = level.getChunkSource().getGeneratorState();
        var names = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Place> out = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= (x0 + size) >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= (z0 + size) >> 4; cz++) {
                int x = cx, z = cz;
                if (state.possibleStructureSets().stream().noneMatch(s -> s.unwrapKey().filter(k -> k.location().getNamespace().equals(AlekseysHordes.MODID)).isPresent()
                        && s.value().placement().isStructureChunk(state, x, z))) continue;
                for (StructureStart start : level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS).getAllStarts().values()) {
                    var id = names.getKey(start.getStructure());
                    if (start.isValid() && id != null && id.getNamespace().equals(AlekseysHordes.MODID)) out.add(new Place(id.getPath(), start.getBoundingBox()));
                }
            }
        }
        return out;
    }

    private static int built(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        int n = 2 * radius, x0 = (int) src.getPosition().x - radius, z0 = (int) src.getPosition().z - radius;
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        int[] ground = new int[n * n];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int cx = x0 >> 4; cx <= (x0 + n - 1) >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= (z0 + n - 1) >> 4; cz++) {
                var chunk = level.getChunk(cx, cz);
                for (int i = 0; i < 256; i++) {
                    int x = (cx << 4) + (i & 15), z = (cz << 4) + (i >> 4), a = x - x0, b = z - z0;
                    if (a < 0 || b < 0 || a >= n || b >= n) continue;
                    int y = ground[a * n + b] = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    BlockState s = chunk.getBlockState(p.set(x, y, z));
                    while (s.getMapColor(level, p).col == 0 && y > level.getMinBuildHeight()) s = chunk.getBlockState(p.setY(--y));
                    img.setRGB(a, b, s.getMapColor(level, p).col);
                }
            }
        }
        for (int a = n - 1; a > 0; a--) {
            for (int b = n - 1; b > 0; b--) {
                img.setRGB(a, b, shade(img.getRGB(a, b), 1 + Math.clamp((ground[a * n + b] - ground[(a - 1) * n + b - 1]) * 0.12, -0.5, 0.4)));
            }
        }
        Arrays.sort(ground);
        report(src, "built heights 5/25/50/75%%: %d %d %d %d".formatted(ground[n * n / 20], ground[n * n / 4], ground[n * n / 2], ground[n * n * 3 / 4]));
        return save(src, img, "hordemap-built.png");
    }

    private static int shade(int rgb, double f) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * f), g = (int) Math.min(255, (rgb >> 8 & 255) * f), b = (int) Math.min(255, (rgb & 255) * f);
        return r << 16 | g << 8 | b;
    }

    private static void report(CommandSourceStack src, String line) {
        LogUtils.getLogger().info("[hordemap] {}", line);
        src.sendSuccess(() -> Component.literal(line), false);
    }

    private static int save(CommandSourceStack src, BufferedImage img, String name) {
        Path file = src.getServer().getServerDirectory().resolve(name).toAbsolutePath();
        try {
            ImageIO.write(img, "png", file.toFile());
        } catch (IOException e) {
            src.sendFailure(Component.literal("Could not write " + file + ": " + e.getMessage()));
            return 0;
        }
        report(src, "map: " + file);
        return 1;
    }
}
