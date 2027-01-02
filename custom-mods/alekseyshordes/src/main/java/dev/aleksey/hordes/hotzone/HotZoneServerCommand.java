package dev.aleksey.hordes.hotzone;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import dev.aleksey.hordes.hotzone.arena.ArenaCommand;
import dev.aleksey.hordes.hotzone.arena.Arenas;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * /hordezone: the real hot zones (op level 2). /hotzone without "horde" only shows the look. All of them mean the zone
 * closest to you, or the one whose arena you are in.
 * - /hordezone                        how each zone stands
 * - /hordezone goto border|tower|bunker  takes you to just outside its border, or to the door of the nearest tower or bunker zone
 * - /hordezone grow <days>            as if nobody had fought it for days
 * - /hordezone heal <minutes>         as if nobody had been in it for minutes, after the wait
 * - /hordezone left <streets> <tower> leaves only that many zombies; 0 0 clears it
 * - /hordezone reset                  back to day 1, also after it was cleared
 * - /hordezone portal open|enter|leave  clears the zone and opens its portal (again); takes you in or out without it
 * - /hordezone fight start|reset|stun   the miniboss: no countdown, from the start, stunned now
 * - /hordezone place | remove         a small test zone without a tower where you stand, in any world
 * - /hordezone fight status | charge | check, and spots | floor | surface | check  for the server test: room to stand in the tower, top of the land here; saving and loading
 */
public final class HotZoneServerCommand {
    private static final int OUTSIDE = 30, ANGLES = 32, TEST_RADIUS = 100, SPOTS = 40;

    private HotZoneServerCommand() {}

    public interface Act { String on(ServerLevel level, HotZones data, HotZone zone, CommandContext<CommandSourceStack> c) throws CommandSyntaxException; }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordezone").requires(s -> s.hasPermission(2)).executes(HotZoneServerCommand::status)
                .then(Commands.literal("goto")
                        .then(Commands.literal("border").executes(c -> run(c, (level, data, zone, x) -> border(level, zone, x.getSource().getPlayerOrException()))))
                        .then(Commands.literal("tower").executes(c -> door(c, false)))
                        .then(Commands.literal("bunker").executes(c -> door(c, true))))
                .then(Commands.literal("grow").then(Commands.argument("days", IntegerArgumentType.integer(1, 1000)).executes(c -> run(c, (level, data, zone, x) -> {
                    zone.grow(IntegerArgumentType.getInteger(x, "days"));
                    return describe(level, zone);
                }))))
                .then(Commands.literal("heal").then(Commands.argument("minutes", IntegerArgumentType.integer(1, 10000)).executes(c -> run(c, (level, data, zone, x) -> {
                    zone.heal(IntegerArgumentType.getInteger(x, "minutes"));
                    return describe(level, zone);
                }))))
                .then(Commands.literal("left").then(Commands.argument("streets", IntegerArgumentType.integer(0, 5000)).then(Commands.argument("tower", IntegerArgumentType.integer(0, 5000)).executes(c -> run(c, (level, data, zone, x) -> {
                    if (zone.leave(IntegerArgumentType.getInteger(x, "streets"), IntegerArgumentType.getInteger(x, "tower"))) data.onCleared(level, zone);
                    return describe(level, zone);
                })))))
                .then(Commands.literal("reset").executes(c -> run(c, (level, data, zone, x) -> {
                    HotZoneFight.remove(level, zone);
                    Arenas.close(level, zone);
                    return describe(level, data.renew(zone, today(level)));
                })))
                .then(ArenaCommand.portal()).then(ArenaCommand.fight())
                .then(Commands.literal("place").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    HotZones data = HotZones.get(level.getServer());
                    removeTest(level, data);
                    BlockPos at = BlockPos.containing(c.getSource().getPosition());
                    HotZone zone = new HotZone(HotZone.TEST, "Test", at.getX(), at.getZ(), TEST_RADIUS, null, false, 0, today(level));
                    data.zones.add(zone);
                    data.setDirty();
                    return say(c.getSource(), describe(level, zone));
                }))
                .then(Commands.literal("remove").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    return say(c.getSource(), removeTest(level, HotZones.get(level.getServer())) ? "Test zone removed." : "There is no test zone.");
                }))
                .then(Commands.literal("spots").executes(c -> run(c, (level, data, zone, x) -> {
                    int found = 0;
                    for (int i = 0; i < SPOTS; i++) if (HotZoneFight.floor(level, zone, BlockPos.containing(x.getSource().getPosition()), level.getRandom()) != null) found++;
                    return found + " of " + SPOTS + " times found room inside.";
                })))
                .then(Commands.literal("floor").executes(c -> run(c, (level, data, zone, x) -> {
                    BlockPos at = HotZoneFight.floor(level, zone, BlockPos.containing(x.getSource().getPosition()), level.getRandom());
                    return at == null ? "No room." : at.getX() + " " + at.getY() + " " + at.getZ();
                })))
                .then(Commands.literal("surface").executes(c -> {
                    BlockPos at = BlockPos.containing(c.getSource().getPosition());
                    return say(c.getSource(), at.getX() + " " + c.getSource().getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) + " " + at.getZ());
                }))
                .then(Commands.literal("check").executes(c -> run(c, (level, data, zone, x) -> {
                    HotZone again = HotZone.load(zone.save());
                    return again.save().equals(zone.save()) && describe(level, again).equals(describe(level, zone)) ? "Saving and loading keeps the zone." : "LOST: " + zone.save() + " became " + again.save();
                }))));
    }

    /** Does it with the zone closest to where the command comes from. */
    public static int run(CommandContext<CommandSourceStack> c, Act act) throws CommandSyntaxException {
        ServerLevel level = c.getSource().getServer().overworld();
        HotZones data = HotZones.get(level.getServer());
        var at = c.getSource().getPosition();
        HotZone zone = data.zones.stream().min(Comparator.comparingDouble(z -> z.distance(at.x, at.z))).orElse(null);
        HotZone here = Arenas.zoneOf(c.getSource().getLevel(), at.x);
        if (here != null) zone = here;
        if (zone == null) {
            c.getSource().sendFailure(none(level));
            return 0;
        }
        String said = act.on(level, data, zone, c);
        data.setDirty();
        return say(c.getSource(), said);
    }

    private static Component none(ServerLevel level) {
        return Component.literal(level.getChunkSource().getGenerator() instanceof AtlantaGenerator ? "No hot zone is switched on in config/alekseyshordes-hotzones.toml."
                : "This world has no hot zones: they are on the Atlanta map. /hordezone place makes a small one here.");
    }

    /** Kills what is left of it, as the command "left 0 0" does. */
    public static void clear(ServerLevel level, HotZone zone) {
        if (zone.leave(0, 0)) HotZones.get(level.getServer()).onCleared(level, zone);
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getServer().overworld();
        var zones = HotZones.get(level.getServer()).all();
        if (zones.isEmpty()) {
            c.getSource().sendFailure(none(level));
            return 0;
        }
        for (HotZone z : zones) say(c.getSource(), describe(level, z));
        return zones.size();
    }

    private static String describe(ServerLevel level, HotZone z) {
        if (z.cleared()) return String.format(Locale.ROOT, "Hot zone %s at %d %d: cleared, %s.", z.name, z.x, z.z, z.beaten() ? "miniboss beaten" : z.portal() == null ? "no portal yet" : "portal open");
        return String.format(Locale.ROOT, "Hot zone %s at %d %d: radius %.0f, grown %d days, streets %d of %d, %s %d of %d, %d standing now%s.", z.name, z.x, z.z, z.radius(), z.days(),
                z.streets(), z.streetsFull(), z.bunker ? "bunker" : "tower", z.inside(), z.insideFull(), HotZoneFight.alive(level, z).size(), z.heals() ? "" : ", no longer heals");
    }

    private static boolean removeTest(ServerLevel level, HotZones data) {
        for (HotZone z : data.zones) if (z.id == HotZone.TEST) {
            HotZoneFight.remove(level, z);
            Arenas.close(level, z);
        }
        data.setDirty();
        return data.zones.removeIf(z -> z.id == HotZone.TEST);
    }

    private static long today(ServerLevel level) { return level.getDayTime() / 24000L; }

    /** To open ground outside the border, looking in. */
    private static String border(ServerLevel level, HotZone zone, ServerPlayer player) {
        double far = zone.radius() + OUTSIDE;
        int x = zone.x, z = zone.z;
        for (int i = 0; i < ANGLES; i++) {
            double angle = Math.PI / 2 + i * Math.PI * 2 / ANGLES; // from the south, where the tower's front looks
            x = Mth.floor(zone.x + Math.cos(angle) * far);
            z = Mth.floor(zone.z + Math.sin(angle) * far);
            if (open(level, x, z)) break;
        }
        teleport(level, player, x, z, (float) Math.toDegrees(Math.atan2(x - zone.x, zone.z - z)));
        return "The border is " + OUTSIDE + " blocks ahead. " + describe(level, zone);
    }

    /** To the door of the nearest zone that has this kind of heart; a test zone without one counts as a tower. */
    private static int door(CommandContext<CommandSourceStack> c, boolean bunker) throws CommandSyntaxException {
        ServerLevel level = c.getSource().getServer().overworld();
        var at = c.getSource().getPosition();
        HotZone zone = HotZones.get(level.getServer()).all().stream().filter(z -> z.bunker == bunker)
                .min(Comparator.comparingDouble(z -> z.distance(at.x, at.z))).orElse(null);
        if (zone == null) {
            c.getSource().sendFailure(Component.literal("No " + (bunker ? "bunker" : "tower") + " zone is switched on in this world."));
            return 0;
        }
        BlockPos door = zone.beforeDoor(10); // room for the portal
        int x = door.getX(), z = door.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(x - zone.x, zone.z - z));
        teleport(level, c.getSource().getPlayerOrException(), x, z, yaw);
        return say(c.getSource(), describe(level, zone));
    }

    /** No building there; other worlds are always fine. */
    private static boolean open(ServerLevel level, int x, int z) {
        return !(level.getChunkSource().getGenerator() instanceof AtlantaGenerator)
                || AtlantaPlaces.get().lots().stream().noneMatch(l -> x >= l[0] - 2 && x < l[2] + 2 && z >= l[1] - 2 && z < l[3] + 2);
    }

    private static void teleport(ServerLevel level, ServerPlayer player, int x, int z, float yaw) {
        level.getChunk(x >> 4, z >> 4); // makes the land there first
        player.teleportTo(level, x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, Set.of(), yaw, 0);
    }

    private static int say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
