package dev.aleksey.hordes.loot;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.kit.Kits;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.WorldSpawner;
import dev.aleksey.hordes.survival.BodyHooks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * /horde loot list &lt;container&gt; [tier 0-6] [danger] | row | open &lt;radius&gt; [danger] | refill &lt;radius&gt; | where &lt;radius&gt; | newweek &lt;radius&gt; | theme &lt;radius&gt; [danger] | airdrop | check.
 * place = what kind of place this spot is, as &lt;place|real&gt; = every spot counts as that place until the server stops, dead &lt;count&gt; =
 * bodies of dressed zombies of this place in front of you.
 * list = what a container can hold and how often, row = one of each in front of you, open = fill all containers around you
 * at once, refill = make them unsearched again, where = list them, newweek = treat
 * the buildings here as if a horde night had passed, theme = turn plain supply
 * crates into themed containers as new land does, zone = count buildings, sleeping zombies and containers around you (ZoneCount), airdrop = land one here, check = pool entries that don't exist.
 */
public final class LootCommand {
    private static final int SAMPLES = 3000, LINES = 40;

    private LootCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("loot")
                .then(Commands.literal("list").then(Commands.argument("container", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new TreeSet<>(Scavenge.roller().tableNames()), b))
                        .executes(c -> list(c, Scavenge.tier(c.getSource().getLevel()), 0))
                        .then(Commands.argument("tier", IntegerArgumentType.integer(0, LootRoller.ENDLESS))
                                .executes(c -> list(c, IntegerArgumentType.getInteger(c, "tier"), 0))
                                .then(Commands.argument("danger", IntegerArgumentType.integer(0, LootDanger.MAX))
                                        .executes(c -> list(c, IntegerArgumentType.getInteger(c, "tier"), IntegerArgumentType.getInteger(c, "danger")))))))
                .then(Commands.literal("row").executes(c -> row(c.getSource())))
                .then(Commands.literal("open").then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(c -> each(c, be -> be.fillNow(c.getSource().getLevel())))
                        .then(Commands.argument("danger", IntegerArgumentType.integer(0, LootDanger.MAX))
                                .executes(c -> each(c, be -> be.fillNow(c.getSource().getLevel(), IntegerArgumentType.getInteger(c, "danger")))))))
                .then(Commands.literal("refill").then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(c -> each(c, be -> { be.clearContent(); be.restock(c.getSource().getLevel(), false); }))))
                .then(Commands.literal("where").then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(c -> each(c, be -> {
                            BlockPos p = be.getBlockPos();
                            c.getSource().sendSuccess(() -> Component.literal(be.table() + " " + p.getX() + " " + p.getY() + " " + p.getZ() + "; "), false);
                        }))))
                .then(Commands.literal("newweek").then(Commands.argument("radius", IntegerArgumentType.integer(1, 64)).executes(c -> {
                    int n = LootBuildings.get(c.getSource().getLevel()).nextWeek(BlockPos.containing(c.getSource().getPosition()), IntegerArgumentType.getInteger(c, "radius"));
                    c.getSource().sendSuccess(() -> Component.literal(n + " buildings get new loot spots once you are 40 blocks away, if somebody searched them."), true);
                    return n;
                })))
                .then(Commands.literal("theme").then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(c -> each(c, be -> LootVariety.settle(c.getSource().getLevel(), be.getBlockPos(), LootDanger.at(c.getSource().getLevel(), be.getBlockPos()))))
                        .then(Commands.argument("danger", IntegerArgumentType.integer(0, LootDanger.MAX))
                                .executes(c -> each(c, be -> LootVariety.settle(c.getSource().getLevel(), be.getBlockPos(), IntegerArgumentType.getInteger(c, "danger")))))))
                .then(Commands.literal("zone").then(Commands.argument("radius", IntegerArgumentType.integer(8, 160))
                        .executes(c -> ZoneCount.report(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))
                .then(Commands.literal("airdrop").executes(c -> {
                    ServerLevel level = c.getSource().getLevel();
                    if (Airdrops.get(level).land(level, BlockPos.containing(c.getSource().getPosition()).relative(facing(c.getSource()), 6))) return 1;
                    c.getSource().sendFailure(Component.literal("No room for an airdrop there."));
                    return 0;
                }))
                .then(Commands.literal("place").executes(c -> {
                    BlockPos at = BlockPos.containing(c.getSource().getPosition());
                    c.getSource().sendSuccess(() -> Component.literal("This place counts as: " + LootPlace.at(c.getSource().getLevel(), at)), false);
                    return 1;
                }))
                .then(Commands.literal("as").then(Commands.argument("place", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Stream.of("real"), Scavenge.roller().placeNames().stream()), b))
                        .executes(c -> as(c.getSource(), StringArgumentType.getString(c, "place")))))
                .then(Commands.literal("dead").then(Commands.argument("count", IntegerArgumentType.integer(1, 20))
                        .executes(c -> dead(c.getSource(), IntegerArgumentType.getInteger(c, "count")))))
                .then(Commands.literal("check").executes(c -> {
                    List<String> bad = Scavenge.problems(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.literal(Scavenge.roller().tableNames().size() + " loot pools, " + bad.size() + " problems. " + String.join(", ", bad)), false);
                    return bad.size();
                }));
    }

    private static int as(CommandSourceStack s, String place) {
        boolean real = place.equals("real");
        if (!real && !Scavenge.roller().placeNames().contains(place)) {
            s.sendFailure(Component.literal("Places: real, " + String.join(", ", Scavenge.roller().placeNames())));
            return 0;
        }
        LootPlace.force(real ? null : place);
        s.sendSuccess(() -> Component.literal(real ? "Every place is itself again." : "Every box and every zombie now counts as: " + place), true);
        return 1;
    }

    /** Zombies that surely wear something, killed on the spot, two blocks apart in front of you. */
    private static int dead(CommandSourceStack s, int count) {
        ServerLevel level = s.getLevel();
        Direction ahead = facing(s), along = ahead.getClockWise();
        BlockPos first = BlockPos.containing(s.getPosition()).relative(ahead, 3);
        int n = 0;
        for (int i = 0; i < count; i++) {
            BlightedZombie z = ModEntities.REGULAR_WALKER.get().create(level);
            if (z == null) continue;
            BlockPos at = first.relative(along, i % 5 * 2 - 4).relative(ahead, i / 5 * 2);
            z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            z.addTag(WorldSpawner.TAG);
            int tier = Math.min(5, Scavenge.tier(level));
            z.setWorldTier(tier, tier);
            z.getPersistentData().putBoolean(BodyHooks.DRESSED, true);
            if (!level.addFreshEntity(z)) continue;
            z.kill();
            n++;
        }
        int made = n;
        s.sendSuccess(() -> Component.literal(made + " bodies, dressed for: " + LootPlace.at(level, first)), true);
        return n;
    }

    private static Direction facing(CommandSourceStack s) { return Direction.fromYRot(s.getRotation().y); }

    /** Each container within the radius (cube). */
    private static int each(CommandContext<CommandSourceStack> c, Consumer<SupplyCrateBlockEntity> action) {
        ServerLevel level = c.getSource().getLevel();
        BlockPos at = BlockPos.containing(c.getSource().getPosition());
        int r = IntegerArgumentType.getInteger(c, "radius");
        List<SupplyCrateBlockEntity> found = new ArrayList<>();
        for (int x = (at.getX() - r) >> 4; x <= (at.getX() + r) >> 4; x++) for (int z = (at.getZ() - r) >> 4; z <= (at.getZ() + r) >> 4; z++) {
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            chunk.getBlockEntities().values().forEach(be -> {
                BlockPos d = be.getBlockPos().subtract(at);
                if (be instanceof SupplyCrateBlockEntity crate && Math.max(Math.abs(d.getX()), Math.max(Math.abs(d.getY()), Math.abs(d.getZ()))) <= r) found.add(crate);
            });
        }
        found.forEach(action);
        c.getSource().sendSuccess(() -> Component.literal(found.size() + " containers."), true);
        return found.size();
    }

    /** One of each container on the ground, three blocks in front, looking back at you. */
    private static int row(CommandSourceStack s) {
        ServerLevel level = s.getLevel();
        Direction ahead = facing(s), along = ahead.getClockWise();
        BlockPos at = BlockPos.containing(s.getPosition()).relative(ahead, 3);
        int step = 0;
        for (Block b : LootRegistry.all()) {
            if (b instanceof SupplyCrateBlock) {
                for (CrateKind k : CrateKind.values()) { level.setBlock(at.relative(along, step), SupplyCrateBlock.withKind(k), Block.UPDATE_ALL); step += 2; }
                continue;
            }
            BlockState state = b.defaultBlockState().setValue(ContainerBlock.FACING, ahead.getOpposite());
            BlockPos left = at.relative(along, step);
            // facing back at you, the right half lies further along the row
            level.setBlock(left, state, Block.UPDATE_ALL);
            if (b instanceof LongContainerBlock) {
                level.setBlock(left.relative(LongContainerBlock.toRight(ahead.getOpposite())), state.setValue(LongContainerBlock.PART, LongContainerBlock.Part.RIGHT), Block.UPDATE_ALL);
                step++;
            }
            step += 2;
        }
        s.sendSuccess(() -> Component.literal("Placed one of each loot container."), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c, int tier, int danger) {
        CommandSourceStack s = c.getSource();
        String table = StringArgumentType.getString(c, "container");
        LootRoller roller = Scavenge.roller();
        if (!roller.tableNames().contains(table)) {
            s.sendFailure(Component.literal("Unknown container. Try: " + String.join(", ", new TreeSet<>(roller.tableNames()))));
            return 0;
        }
        SplittableRandom rnd = new SplittableRandom(1);
        Map<String, int[]> seen = new HashMap<>(); // name -> {containers with it, items}
        Map<String, String> names = new HashMap<>();
        for (int i = 0; i < SAMPLES; i++) {
            Set<String> here = new HashSet<>();
            for (LootRoller.Drop d : roller.roll(table, new LootRoller.Context(tier, danger, 1, LootPlace.at(s.getLevel(), BlockPos.containing(s.getPosition()))), rnd)) {
                String key = d.isGun() ? d.spec().replaceAll("GunCurrentAmmoCount.*", "") : d.spec();
                String name = names.computeIfAbsent(key, k -> {
                    ItemStack st = Kits.parse(s.registryAccess(), d.spec(), 1);
                    return st.isEmpty() ? d.spec() : st.getHoverName().getString();
                });
                int[] n = seen.computeIfAbsent(name, k -> new int[2]);
                if (here.add(name)) n[0]++;
                n[1] += d.count();
            }
        }
        s.sendSuccess(() -> Component.literal(table + ", " + (tier == LootRoller.ENDLESS ? "endless" : "H" + tier) + ", danger " + danger + ":").withStyle(net.minecraft.ChatFormatting.GOLD), false);
        seen.entrySet().stream().sorted((a, b) -> b.getValue()[0] - a.getValue()[0]).limit(LINES).forEach(e -> s.sendSuccess(() -> Component.literal(
                String.format(java.util.Locale.ROOT, "%5.1f%%  %s x%.1f", 100.0 * e.getValue()[0] / SAMPLES, e.getKey(), (double) e.getValue()[1] / e.getValue()[0])), false));
        return seen.size();
    }
}
