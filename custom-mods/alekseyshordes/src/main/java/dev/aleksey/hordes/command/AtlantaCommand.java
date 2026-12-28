package dev.aleksey.hordes.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaSpawn;
import dev.aleksey.hordes.atlanta.MapPieceItem;
import dev.aleksey.hordes.atlanta.MapPieces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * Testing the weekly starts and the map pieces, under /hordemap, on the Atlanta map:
 * spawn <week> (go to that week's start), spawncheck, where, pieces [open|give n|learn n|all|clear|test].
 */
final class AtlantaCommand {
    private AtlantaCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> spawn() {
        return Commands.literal("spawn").then(Commands.argument("week", IntegerArgumentType.integer(1, 4)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            int week = IntegerArgumentType.getInteger(c, "week");
            List<int[]> starts = AtlantaSpawn.starts(week);
            int[] at = starts.get(p.getRandom().nextInt(starts.size()));
            BlockPos spot = AtlantaSpawn.spot(p.server.overworld(), at[0], at[1]);
            if (spot == null) return fail(c.getSource(), "No open ground near " + at[0] + " " + at[1]);
            p.teleportTo(p.server.overworld(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, p.getYRot(), 0f);
            return say(c.getSource(), "A week " + week + " start: " + spot.toShortString());
        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> where() {
        return Commands.literal("where").executes(c -> {
            var at = c.getSource().getPosition();
            return say(c.getSource(), "You are at " + (int) at.x + " " + (int) at.z + ", " + (int) Math.hypot(at.x, at.z) + " blocks from the middle of Atlanta");
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> spawncheck() {
        return Commands.literal("spawncheck").executes(c -> spawncheck(c.getSource()));
    }

    static LiteralArgumentBuilder<CommandSourceStack> pieces() {
        return Commands.literal("pieces").executes(c -> status(c.getSource()))
                .then(Commands.literal("open").executes(c -> {
                    MapPieces.send(c.getSource().getPlayerOrException(), true);
                    return 1;
                }))
                .then(Commands.literal("give").then(Commands.argument("piece", IntegerArgumentType.integer(1, MapPieces.COUNT)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.getInventory().placeItemBackInInventory(MapPieces.stack(IntegerArgumentType.getInteger(c, "piece") - 1));
                    return 1;
                })))
                .then(Commands.literal("learn").then(Commands.argument("piece", IntegerArgumentType.integer(1, MapPieces.COUNT)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    MapPieces.get(p.server).learn(p.server, p.getUUID(), IntegerArgumentType.getInteger(c, "piece") - 1);
                    return status(c.getSource());
                })))
                .then(Commands.literal("all").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    MapPieces.get(p.server).set(p.server, p.getUUID(), MapPieces.ALL);
                    return status(c.getSource());
                }))
                .then(Commands.literal("clear").executes(c -> {
                    MapPieces.get(c.getSource().getServer()).forget(c.getSource().getServer());
                    return status(c.getSource());
                }))
                .then(Commands.literal("test").executes(c -> test(c.getSource())))
                .then(Commands.literal("boxes").executes(c -> boxes(c.getSource())));
    }

    /** Containers in the loaded chunks around here that could hold a piece. */
    private static int boxes(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        var middle = net.minecraft.core.SectionPos.of(BlockPos.containing(src.getPosition()));
        int all = 0, can = 0;
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                var chunk = level.getChunkSource().getChunkNow(middle.x() + x, middle.z() + z);
                if (chunk == null) continue;
                for (var e : chunk.getBlockEntities().values()) {
                    if (!(e instanceof dev.aleksey.hordes.loot.SupplyCrateBlockEntity box)
                            || !(box.getBlockState().getBlock() instanceof dev.aleksey.hordes.loot.LootBlock block)) continue;
                    all++;
                    if (MapPieces.chance(block.table(box.getBlockState())) > 0) can++;
                }
            }
        }
        return say(src, "map boxes: " + can + " of " + all + " containers around here can hold a piece");
    }

    /** Your own pieces; from the console, the pieces anybody has. */
    private static int status(CommandSourceStack src) {
        MapPieces map = MapPieces.get(src.getServer());
        int known = src.getPlayer() == null ? map.found() : map.known(src.getPlayer().getUUID());
        List<String> found = new ArrayList<>();
        for (int i = 0; i < MapPieces.COUNT; i++) if ((known & 1 << i) != 0) found.add(MapPieces.label(i));
        return say(src, found.size() + " of " + MapPieces.COUNT + " map pieces: " + String.join(" ", found));
    }

    private static int say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandSourceStack src, String text) {
        src.sendFailure(Component.literal(text));
        return 0;
    }

    /** Looks up every start of every week the way a joining player would get it. */
    private static int spawncheck(CommandSourceStack src) {
        ServerLevel level = src.getServer().overworld();
        if (!AtlantaSpawn.isAtlanta(level)) return fail(src, "Only in a world of the type Atlanta");
        StringBuilder out = new StringBuilder();
        int spots = 0, bad = 0;
        double closer = Double.MAX_VALUE, farthest = 0;
        for (int week = 1; week <= 4; week++) {
            double near = Double.MAX_VALUE, far = 0;
            for (int[] at : AtlantaSpawn.starts(week)) {
                spots++;
                BlockPos p = AtlantaSpawn.spot(level, at[0], at[1]);
                if (p == null) {
                    bad++;
                    out.append(" week ").append(week).append(" no open ground at ").append(at[0]).append(' ').append(at[1]).append(';');
                    continue;
                }
                double centre = Math.hypot(p.getX(), p.getZ()), structure = AtlantaSpawn.toBuilding(p.getX(), p.getZ());
                near = Math.min(near, centre);
                farthest = Math.max(farthest, structure);
                far = Math.max(far, centre);
                if (!AtlantaSpawn.open(level, p) || structure > 200) {
                    bad++;
                    out.append(" week ").append(week).append(" bad at ").append(p.toShortString()).append(", structure ").append((int) structure).append(';');
                }
            }
            if (far >= closer) {
                bad++;
                out.append(" week ").append(week).append(" is not closer than the week before;");
            }
            closer = near;
            out.append(" week ").append(week).append(": ").append((int) near).append('-').append((int) far).append(" from the middle;");
        }
        return say(src, "spawncheck: " + spots + " starts, " + bad + " bad, a building at most " + (int) farthest + " blocks away." + out);
    }

    /** Fills real containers one after another and reads what they hold until the whole map is known. Puts the map back after. */
    private static int test(CommandSourceStack src) {
        ServerLevel level = src.getServer().overworld();
        if (!AtlantaSpawn.isAtlanta(level)) return fail(src, "Only in a world of the type Atlanta");
        MapPieces map = MapPieces.get(src.getServer());
        var before = map.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        map.forget(src.getServer());
        var tester = net.minecraft.Util.NIL_UUID;
        BlockPos at = BlockPos.containing(src.getPosition().x, 250, src.getPosition().z);
        level.getChunkAt(at);
        var cabinet = BuiltInRegistries.BLOCK.get(AlekseysHordes.id("filing_cabinet"));
        int boxes = 0, doubles = 0;
        while (map.found() != MapPieces.ALL && boxes < 600) {
            level.setBlockAndUpdate(at, cabinet.defaultBlockState());
            if (!(level.getBlockEntity(at) instanceof dev.aleksey.hordes.loot.SupplyCrateBlockEntity box)) break;
            box.fillNow(level, 0);
            boxes++;
            for (int i = 0; i < box.getContainerSize(); i++) {
                var stack = box.getItem(i);
                if (stack.getItem() instanceof MapPieceItem && !map.learn(src.getServer(), tester, MapPieces.piece(stack))) doubles++;
            }
            level.removeBlockEntity(at); // so nothing spills
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }
        int found = Integer.bitCount(map.found());
        map.restore(src.getServer(), before);
        return say(src, "pieces test: " + found + " of " + MapPieces.COUNT + " found in " + boxes + " filing cabinets, " + doubles + " doubles");
    }
}
