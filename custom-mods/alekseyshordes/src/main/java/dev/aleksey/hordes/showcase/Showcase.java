package dev.aleksey.hordes.showcase;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.loot.ContainerBlock;
import dev.aleksey.hordes.loot.LongContainerBlock;
import dev.aleksey.hordes.loot.LootBlock;
import dev.aleksey.hordes.loot.LootDanger;
import dev.aleksey.hordes.loot.LootSpots;
import dev.aleksey.hordes.loot.LootVariety;
import dev.aleksey.hordes.loot.Scavenge;
import dev.aleksey.hordes.loot.SupplyCrateBlockEntity;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The showcase: every structure template of this mod in a labelled grid on a flat world. New templates appear by
 * themselves. In a world that carries the showcase marker it builds on first join and again after every mod update,
 * which is how the shipped world stays current without shipping any region files.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Showcase {
    /** Templates under structure/gemini/ are the ones Aleksey designs with Gemini; they get their own side. */
    private static final String GEMINI = "gemini";
    private static final ResourceLocation MARKER = AlekseysHordes.id("showcase/marker.json");
    private static final String TAG_LABEL = "horde_showcase", TAG_MARK = "horde_showcase_mark";
    private static final int ROW_WIDTH = 320, GAP = 10, SIDE_GAP = 32, SETTLE_TICKS = 40;

    /** Work still to do, one building per tick. */
    private static final ArrayDeque<Runnable> JOBS = new ArrayDeque<>();
    private static final Set<ChunkPos> FORCED = new HashSet<>();
    private static int wait;

    private Showcase() {}

    public static boolean isShowcaseWorld(MinecraftServer server) {
        return server.getResourceManager().getResource(MARKER).isPresent();
    }

    public static boolean busy() { return !JOBS.isEmpty(); }

    // ---------------------------------------------------------------- events

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!JOBS.isEmpty()) {
            if (wait > 0) wait--;
            else JOBS.poll().run();
            return;
        }
        if (server.getTickCount() % 100 != 20 || server.getPlayerList().getPlayers().isEmpty() || !isShowcaseWorld(server)) return;
        ShowcaseState st = ShowcaseState.get(server);
        if (st.stamp.equals(stamp(server))) return;
        boolean first = st.corner == null;
        ServerLevel level = server.overworld();
        say(server, Component.literal(first ? "Building the showcase..." : "New pack version: rebuilding the showcase...")
                .withStyle(ChatFormatting.GOLD));
        build(level);
    }

    /** A save left in the middle of a build starts over, because the stamp is only written at the end. */
    @SubscribeEvent
    public static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        JOBS.clear();
        FORCED.clear();
    }

    /** No walkers wander into the showcase while mob spawning is off. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity().getTags().contains("day_walker")
                && !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) && isShowcaseWorld(level.getServer())) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- building

    private static String stamp(MinecraftServer server) {
        String version = ModList.get().getModContainerById(AlekseysHordes.MODID)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("?");
        return version + " " + templates(server).hashCode();
    }

    private static List<ResourceLocation> templates(MinecraftServer server) {
        return server.getStructureManager().listTemplates()
                .filter(id -> id.getNamespace().equals(AlekseysHordes.MODID))
                .distinct()
                .sorted(Comparator.comparing((ResourceLocation id) -> category(id.getPath()))
                        .thenComparing(id -> family(id.getPath())).thenComparing(ResourceLocation::getPath))
                .toList();
    }

    public static final List<String> CATEGORIES = List.of("landmarks", "city", "town", "streets", "other", GEMINI);
    private static final Pattern STREET = Pattern.compile("town/(prop|crossing|end|side|main|homes|roadside|trailers)(_.*)?");

    /** Which part of the grid a template (by path) stands in. */
    public static String category(String path) {
        if (path.startsWith("landmark/")) return "landmarks";
        if (path.startsWith("city/")) return "city";
        if (path.startsWith("gemini/")) return GEMINI;
        if (path.startsWith("town/")) return STREET.matcher(path).matches() ? "streets" : "town";
        return "other";
    }

    /** The path without its variant ending: town/ranch_burnt_2 and town/ranch_looted_1 are both town/ranch. */
    public static String family(String path) {
        return path.replaceFirst("_(boarded|burnt|looted|overgrown|collapsed)(_\\d+)?$", "").replaceFirst("_\\d+$", "");
    }

    /** How many layers of each template sit above its ground layer, read from the template pools ("ground", default 1). */
    private static Map<ResourceLocation, Integer> grounds(MinecraftServer server) {
        Map<ResourceLocation, Integer> out = new HashMap<>();
        server.getResourceManager().listResources("worldgen/template_pool", p -> p.getPath().endsWith(".json")).forEach((file, res) -> {
            if (!file.getNamespace().equals(AlekseysHordes.MODID)) return;
            try (Reader r = res.openAsReader()) {
                for (JsonElement e : JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("elements")) {
                    JsonObject el = e.getAsJsonObject().getAsJsonObject("element");
                    if (el.has("location") && el.has("ground")) {
                        out.put(ResourceLocation.parse(el.get("location").getAsString()), el.get("ground").getAsInt());
                    }
                }
            } catch (Exception ex) {
                LogUtils.getLogger().warn("showcase: cannot read {}: {}", file, ex.toString());
            }
        });
        return out;
    }

    /** Where the shipped world's grid starts: just south-east of the spawn point, at ground level. */
    public static BlockPos home(ServerLevel level) {
        level.getChunk(0, 0);
        return new BlockPos(16, level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0) - 1, 16);
    }

    /** One side of the showcase: rows that run east from the start, or west of it, one category after another. */
    private static List<ShowcaseState.Plot> grid(MinecraftServer server, BlockPos start, List<ResourceLocation> ids,
                                                 Map<ResourceLocation, Integer> grounds, boolean westward) {
        List<ShowcaseState.Plot> plots = new ArrayList<>();
        int used = 0, z = start.getZ(), depth = 0;
        String group = null;
        for (ResourceLocation id : ids) {
            StructureTemplate t = server.getStructureManager().get(id).orElse(null);
            if (t == null) continue;
            Vec3i size = t.getSize();
            String g = category(id.getPath());
            if (group != null && (!g.equals(group) || used + size.getX() > ROW_WIDTH)) {
                used = 0;
                z += depth + GAP;
                depth = 0;
            }
            group = g;
            int x = westward ? start.getX() - used - size.getX() : start.getX() + used;
            BlockPos origin = new BlockPos(x, start.getY() - (grounds.getOrDefault(id, 1) - 1), z);
            // one block of margin, and the row in front for the sign
            plots.add(new ShowcaseState.Plot(id.toString(), origin, new BoundingBox(x - 1, origin.getY(), z - 1,
                    x + size.getX(), origin.getY() + size.getY() + 6, z + size.getZ() + 2)));
            used += size.getX() + GAP;
            depth = Math.max(depth, size.getZ());
        }
        return plots;
    }

    /** The strip just north of both grids, where the two sides are named. */
    private static BoundingBox sideLabels(BlockPos corner) {
        return new BoundingBox(corner.getX() - SIDE_GAP, corner.getY(), corner.getZ() - 8, corner.getX(), corner.getY() + 6, corner.getZ() - 4);
    }

    private static void nameSides(ServerLevel level, BlockPos corner, boolean geminiEmpty) {
        BoundingBox strip = sideLabels(corner);
        for (Entity e : level.getEntities((Entity) null, around(strip), e -> e.getTags().contains(TAG_LABEL))) e.discard();
        int middle = corner.getX() - SIDE_GAP / 2;
        floating(level, middle + 12.5, corner.getY() + 4, corner.getZ() - 5.5, "OUR BUILDINGS", 4);
        floating(level, middle - 11.5, corner.getY() + 4, corner.getZ() - 5.5,
                geminiEmpty ? "GEMINI'S BUILDINGS\n(none in the pack yet)" : "GEMINI'S BUILDINGS", 4);
    }

    private static void floating(ServerLevel level, double x, double y, double z, String text, int scale) {
        String json = Component.Serializer.toJson(Component.literal(text), level.registryAccess());
        summon(level, "text_display " + x + " " + y + " " + z
                + " {text:'" + json.replace("\\", "\\\\").replace("'", "\\'") + "',billboard:\"center\",Tags:[\"" + TAG_LABEL + "\"],"
                + "transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[" + scale + "f," + scale + "f," + scale
                + "f],right_rotation:[0f,0f,0f,1f]}}");
    }

    /** Clears what was there and lays every template out again. Needs a flat world and a corner in the saved state. */
    public static void build(ServerLevel level) {
        MinecraftServer server = level.getServer();
        ShowcaseState st = ShowcaseState.get(server);
        if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource)) return;
        if (st.corner == null) st.corner = home(level); // before anything is built over the spawn point
        quiet(level);

        Map<ResourceLocation, Integer> grounds = grounds(server);
        // ours start at the corner and run east; Gemini's mirror them on the west side of the spawn point
        Map<Boolean, List<ResourceLocation>> sides = templates(server).stream()
                .collect(Collectors.partitioningBy(id -> category(id.getPath()).equals(GEMINI)));
        List<ShowcaseState.Plot> plots = new ArrayList<>(grid(server, st.corner, sides.get(false), grounds, false));
        plots.addAll(grid(server, st.corner.west(SIDE_GAP), sides.get(true), grounds, true));

        List<ShowcaseState.Plot> old = List.copyOf(st.plots);
        st.plots.clear();
        st.plots.addAll(plots);
        st.stamp = "";
        st.setDirty();

        JOBS.clear();
        for (ShowcaseState.Plot p : old) force(level, p.box());
        for (ShowcaseState.Plot p : plots) force(level, p.box());
        force(level, sideLabels(st.corner));
        wait = SETTLE_TICKS; // entities of the forced chunks load a little later
        for (ShowcaseState.Plot p : old) JOBS.add(() -> clear(level, p, st.corner.getY()));
        for (ShowcaseState.Plot p : plots) JOBS.add(() -> place(level, p));
        JOBS.add(() -> {
            nameSides(level, st.corner, sides.get(true).isEmpty());
            st.stamp = stamp(server);
            st.setDirty();
            unforce(level);
            say(server, Component.literal("Showcase ready: " + st.plots.size() + " buildings.").withStyle(ChatFormatting.GREEN));
            menu(server, c -> say(server, c));
        });
    }

    /** Fresh loot on newly rolled spots in the given buildings, nearest first. Nothing else of a building is touched. */
    public static void refill(ServerLevel level, List<ShowcaseState.Plot> plots, Vec3 near) {
        plots.stream().sorted(Comparator.comparingDouble((ShowcaseState.Plot p) -> p.box().getCenter().distToCenterSqr(near)))
                .forEach(p -> JOBS.add(() -> {
                    ResourceLocation id = ResourceLocation.parse(p.id());
                    deal(level, p, id);
                    for (BlockEntity be : containers(level, p)) {
                        if (be instanceof SupplyCrateBlockEntity crate) {
                            crate.clearContent();
                            crate.restock(level, false);
                            crate.fillNow(level, id);
                        }
                    }
                }));
        JOBS.add(() -> say(level.getServer(), Component.literal("Loot refilled on new spots (tier H" + Scavenge.tier(level) + ").")
                .withStyle(ChatFormatting.GREEN)));
    }

    /** Puts the sleeping zombies of every building in, or takes them out. The buildings stay as they are. */
    public static void sleepers(ServerLevel level, boolean on) {
        ShowcaseState st = ShowcaseState.get(level.getServer());
        st.sleepers = on;
        st.setDirty();
        for (ShowcaseState.Plot p : st.plots) force(level, p.box());
        wait = SETTLE_TICKS; // the mobs already there load a little after their chunks
        // every block of the template is ignored, which leaves only its entities
        BlockIgnoreProcessor noBlocks = new BlockIgnoreProcessor(BuiltInRegistries.BLOCK.stream().toList());
        for (ShowcaseState.Plot p : st.plots) {
            JOBS.add(() -> {
                for (Entity e : level.getEntities((Entity) null, around(p.box()), e -> e instanceof Mob)) e.discard();
                StructureTemplate t = level.getServer().getStructureManager().get(ResourceLocation.parse(p.id())).orElse(null);
                if (on && t != null) {
                    t.placeInWorld(level, p.origin(), p.origin(), new StructurePlaceSettings().addProcessor(noBlocks)
                            .setKnownShape(true), level.getRandom(), 2 | 16);
                    post(level, p);
                }
            });
        }
        JOBS.add(() -> {
            unforce(level);
            say(level.getServer(), Component.literal("Sleepers are " + (on ? "on." : "off.")).withStyle(ChatFormatting.GREEN));
        });
    }

    /** Stops everything that would disturb a look around. */
    private static void quiet(ServerLevel level) {
        MinecraftServer server = level.getServer();
        GameRules rules = level.getGameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        rules.getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        rules.getRule(GameRules.RULE_MOBGRIEFING).set(false, server);
        level.setDayTime(6000);
        HordeState horde = HordeState.get(server);
        horde.enabled = false;
        horde.setDirty();
    }

    private static void force(ServerLevel level, BoundingBox b) {
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) FORCED.add(new ChunkPos(cx, cz));
            }
        }
    }

    private static void unforce(ServerLevel level) {
        for (ChunkPos c : FORCED) level.setChunkForced(c.x, c.z, false);
        FORCED.clear();
    }

    private static AABB around(BoundingBox b) {
        return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1).inflate(2);
    }

    private static void discardEntities(ServerLevel level, BoundingBox b) {
        for (Entity e : level.getEntities((Entity) null, around(b), e -> !(e instanceof Player))) e.discard();
    }

    /** Puts a plot's box back to flat ground. */
    private static void clear(ServerLevel level, ShowcaseState.Plot plot, int ground) {
        BoundingBox b = plot.box();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = b.maxY(); y >= b.minY(); y--) {
            BlockState want = y > ground ? Blocks.AIR.defaultBlockState()
                    : y == ground ? Blocks.GRASS_BLOCK.defaultBlockState()
                    : y >= ground - 3 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    pos.set(x, y, z);
                    if (level.getBlockState(pos) == want) continue;
                    Clearable.tryClear(level.getBlockEntity(pos)); // or it would spill its loot
                    level.setBlock(pos, want, 2 | 16);
                }
            }
        }
        discardEntities(level, b);
    }

    private static void place(ServerLevel level, ShowcaseState.Plot plot) {
        ResourceLocation id = ResourceLocation.parse(plot.id());
        StructureTemplate t = level.getServer().getStructureManager().get(id).orElse(null);
        if (t == null) return;
        ShowcaseState st = ShowcaseState.get(level.getServer());
        t.placeInWorld(level, plot.origin(), plot.origin(), new StructurePlaceSettings()
                .addProcessor(JigsawReplacementProcessor.INSTANCE).setKnownShape(true), level.getRandom(), 2 | 16);
        if (!st.sleepers) {
            for (Entity e : level.getEntities((Entity) null, around(plot.box()), e -> e instanceof Mob)) e.discard();
        }
        stock(level, plot, id);
        label(level, plot, t.getSize(), st.corner.getY());
    }

    /**
     * Templates hold plain supply crates. In generated land those become themed containers and roll for the danger of
     * the place; a template placed by code has to ask for both.
     */
    private static void stock(ServerLevel level, ShowcaseState.Plot plot, ResourceLocation id) {
        int danger = LootDanger.of(level, id);
        deal(level, plot, id);
        for (BlockEntity be : containers(level, plot)) LootVariety.settle(level, be.getBlockPos(), danger);
        for (BlockEntity be : containers(level, plot)) {
            if (be instanceof SupplyCrateBlockEntity crate) crate.fillNow(level, id);
        }
    }

    /** Rolls which of a building's loot spots are filled, after taking away what stood on them. */
    private static void deal(ServerLevel level, ShowcaseState.Plot plot, ResourceLocation id) {
        StructureTemplate t = level.getServer().getStructureManager().get(id).orElse(null);
        if (t == null) return;
        List<StructureTemplate.StructureBlockInfo> spots = t.filterBlocks(plot.origin(), new StructurePlaceSettings(), LootSpots.block());
        for (StructureTemplate.StructureBlockInfo s : spots) {
            BlockState old = level.getBlockState(s.pos());
            if (!(old.getBlock() instanceof LootBlock)) continue;
            Clearable.tryClear(level.getBlockEntity(s.pos())); // or it would spill its loot
            level.setBlock(s.pos(), Blocks.AIR.defaultBlockState(), 2 | 16);
            if (old.getBlock() instanceof LongContainerBlock) {
                BlockPos half = s.pos().relative(LongContainerBlock.toRight(old.getValue(ContainerBlock.FACING)));
                if (level.getBlockState(half).is(old.getBlock())) level.setBlock(half, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
        long salt = level.getRandom().nextLong();
        int danger = LootDanger.of(level, id);
        for (StructureTemplate.StructureBlockInfo s : spots) {
            if (s.nbt() != null) LootSpots.resolve(level, s.pos(), s.state(), s.nbt().getCompound("Spot"), danger, salt);
        }
        if (!spots.isEmpty()) post(level, plot);
    }

    private static void post(ServerLevel level, ShowcaseState.Plot plot) {
        LootSpots.guardAll(level, plot.box(), containers(level, plot).stream().map(BlockEntity::getBlockPos).toList());
    }

    private static void label(ServerLevel level, ShowcaseState.Plot plot, Vec3i size, int ground) {
        String name = title(plot.id());
        Map<String, Integer> boxes = new TreeMap<>();
        for (BlockEntity be : containers(level, plot)) boxes.merge(kind(be.getBlockState()), 1, Integer::sum);
        List<String> parts = new ArrayList<>();
        boxes.forEach((k, n) -> parts.add(n + " " + k));

        BlockPos sign = new BlockPos(plot.origin().getX() + size.getX() / 2, ground + 1, plot.origin().getZ() + size.getZ() + 1);
        level.setBlock(sign, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0), 2);
        if (level.getBlockEntity(sign) instanceof SignBlockEntity s) {
            int total = boxes.values().stream().mapToInt(Integer::intValue).sum();
            SignText text = s.getFrontText()
                    .setMessage(0, Component.literal(name).withStyle(s2 -> s2.withClickEvent(
                            new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/hordeshowcase loot " + key(plot.id())))))
                    .setMessage(1, Component.literal(size.getX() + "x" + size.getY() + "x" + size.getZ()))
                    .setMessage(2, Component.literal(total + " loot box" + (total == 1 ? "" : "es")))
                    .setMessage(3, Component.literal("click: what's in it"));
            s.setText(text, true);
            s.setWaxed(true);
        }
        String line = name + (parts.isEmpty() ? "" : "\n" + String.join(", ", parts));
        floating(level, sign.getX() + 0.5, plot.origin().getY() + size.getY() + 2, sign.getZ() + 0.5, line, 2);
    }

    private static void summon(ServerLevel level, String what) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), "summon minecraft:" + what);
    }

    // ---------------------------------------------------------------- loot

    /** Every loot container of this mod inside a plot. */
    private static List<BlockEntity> containers(ServerLevel level, ShowcaseState.Plot plot) {
        BoundingBox b = plot.box();
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    ResourceLocation block = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
                    if (be instanceof Container && be instanceof MenuProvider && b.isInside(be.getBlockPos())
                            && block.getNamespace().equals(AlekseysHordes.MODID)) out.add(be);
                }
            }
        }
        return out;
    }

    /** "weapons" for a supply crate of that kind, otherwise the block's own name. */
    private static String kind(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals("kind")) return state.getValue(p).toString().toLowerCase(java.util.Locale.ROOT);
        }
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().replace('_', ' ');
    }

    /** Opens (and so rolls) every container of a building and totals what is inside. */
    public static List<Component> loot(ServerLevel level, ShowcaseState.Plot plot) {
        FakePlayer opener = FakePlayerFactory.getMinecraft(level); // gets everything at once, and needs no one online
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Component> names = new HashMap<>();
        Map<String, Integer> boxes = new TreeMap<>();
        for (BlockEntity be : containers(level, plot)) {
            boxes.merge(kind(be.getBlockState()), 1, Integer::sum);
            AbstractContainerMenu menu = ((MenuProvider) be).createMenu(0, opener.getInventory(), opener);
            Container c = (Container) be;
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (s.isEmpty()) continue;
                // every TaCZ round shares one item and one server-side name; the custom data tells the calibres apart
                String key = BuiltInRegistries.ITEM.getKey(s.getItem()) + " " + s.get(DataComponents.CUSTOM_DATA);
                counts.merge(key, s.getCount(), Integer::sum);
                names.putIfAbsent(key, s.getHoverName());
            }
            if (menu != null) menu.removed(opener);
        }
        List<Component> out = new ArrayList<>();
        out.add(Component.literal("== " + title(plot.id()) + ": " + (boxes.isEmpty() ? "no loot boxes" : boxes.toString()) + " ==")
                .withStyle(ChatFormatting.GOLD));
        counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).forEach(e ->
                out.add(Component.literal("  " + e.getValue() + " x ").append(names.get(e.getKey()))));
        return out;
    }

    /** Glowing outlines on every container, visible through walls. */
    public static int highlight(ServerLevel level, boolean on) {
        int n = 0;
        for (ShowcaseState.Plot p : ShowcaseState.get(level.getServer()).plots) {
            for (Entity e : level.getEntities((Entity) null, around(p.box()), e -> e.getTags().contains(TAG_MARK))) e.discard();
            if (!on) continue;
            for (BlockEntity be : containers(level, p)) {
                BlockPos at = be.getBlockPos();
                summon(level, "block_display " + at.getX() + " " + at.getY() + " " + at.getZ() + " {block_state:{Name:\""
                        + BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()) + "\"},Glowing:1b,Tags:[\"" + TAG_MARK + "\"]}");
                n++;
            }
        }
        return n;
    }

    // ---------------------------------------------------------------- talking to the player

    /** "alekseyshordes:landmark/gas_station" -> "Gas station". */
    public static String title(String id) {
        String s = id.substring(id.lastIndexOf(id.contains("/") ? '/' : ':') + 1).replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** The name used in commands: the template path, such as landmark/gas_station. */
    public static String key(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    public static MutableComponent button(String label, String command, ChatFormatting colour) {
        return Component.literal("[" + label + "]").withStyle(s -> s.withColor(colour)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    /** The top menu: the parts of the grid and the switches. The full list would flood the chat. */
    public static void menu(MinecraftServer server, java.util.function.Consumer<Component> out) {
        out.accept(Component.literal("== Showcase (/hordeshowcase brings this back) ==").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        MutableComponent parts = Component.literal("Browse: ");
        for (String c : CATEGORIES) {
            long n = ShowcaseState.get(server).plots.stream().filter(p -> category(key(p.id())).equals(c)).count();
            if (n > 0) parts.append(button(c + " " + n, "/hordeshowcase list " + c, ChatFormatting.GREEN)).append(" ");
        }
        out.accept(parts);
        out.accept(Component.literal("Ours are east of the spawn point, Gemini's are west.").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Where you stand: ")
                .append(button("what's in it", "/hordeshowcase loot here", ChatFormatting.AQUA)).append(" ")
                .append(button("new loot", "/hordeshowcase reroll here", ChatFormatting.YELLOW))
                .append("  (or right-click a building's sign)"));
        MutableComponent tiers = Component.literal("Loot tier: ");
        for (int t = 1; t <= 5; t++) tiers.append(button("H" + t, "/hordeshowcase tier " + t, ChatFormatting.LIGHT_PURPLE)).append(" ");
        out.accept(tiers);
        out.accept(button("show loot boxes", "/hordeshowcase highlight on", ChatFormatting.AQUA).append(" ")
                .append(button("hide", "/hordeshowcase highlight off", ChatFormatting.GRAY)).append("  Sleepers: ")
                .append(button("on", "/hordeshowcase sleepers on", ChatFormatting.RED)).append(" ")
                .append(button("off", "/hordeshowcase sleepers off", ChatFormatting.GRAY)).append("  ")
                .append(button("new loot everywhere", "/hordeshowcase reroll all", ChatFormatting.YELLOW)).append("  ")
                .append(button("reset buildings", "/hordeshowcase build", ChatFormatting.RED)));
    }

    /** Teleport buttons for one part of the grid, one per building; its variants stand side by side. */
    public static void list(MinecraftServer server, String category, java.util.function.Consumer<Component> out) {
        Map<String, String> families = new LinkedHashMap<>();
        for (ShowcaseState.Plot p : ShowcaseState.get(server).plots) {
            String key = key(p.id());
            if (category(key).equals(category)) families.putIfAbsent(family(key), key);
        }
        out.accept(Component.literal("== " + category + " (click to go there) ==").withStyle(ChatFormatting.GOLD));
        MutableComponent line = Component.empty();
        int n = 0;
        for (Map.Entry<String, String> f : families.entrySet()) {
            line.append(button(title(f.getKey()), "/hordeshowcase tp " + f.getValue(), ChatFormatting.GREEN)).append(" ");
            if (++n % 4 == 0) {
                out.accept(line);
                line = Component.empty();
            }
        }
        if (n % 4 != 0) out.accept(line);
    }

    private static void say(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(c, false);
    }
}
