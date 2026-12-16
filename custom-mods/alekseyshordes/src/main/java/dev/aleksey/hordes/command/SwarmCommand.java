package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.aleksey.hordes.swarm.Swarm;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * /hordeswarm: group AI status and load tests. Op level 2.
 * - /hordeswarm             roles from the last group pass and the server's average tick time
 * - /hordeswarm on|off      switch the group AI (to compare tick times); on again after a restart
 * - /hordeswarm spawn <n>   n zombies on a ring 30 blocks around you, like a horde arriving
 */
public final class SwarmCommand {
    private SwarmCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordeswarm").requires(s -> s.hasPermission(2))
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("on").executes(c -> toggle(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> toggle(c.getSource(), false)))
                .then(Commands.literal("spawn").then(Commands.argument("count", IntegerArgumentType.integer(1, 1000))
                        .executes(c -> spawn(c.getSource(), IntegerArgumentType.getInteger(c, "count"))))));
    }

    private static int status(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        Swarm.Stats s = Swarm.stats(level);
        double mspt = level.getServer().getAverageTickTimeNanos() / 1_000_000.0;
        src.sendSuccess(() -> Component.literal(String.format(
                "Swarm %s: %d front, %d pack, %d besieging (%d sieges), %d searching, %d unaware or lost track, %d idle, %d asleep or dormant, %d groups. Group pass %.2f ms. Server tick %.1f ms (limit 50).",
                Swarm.enabled ? "on" : "off", s.front(), s.pack(), s.siege(), s.sieges(), s.search(), s.unaware(), s.idle(), s.inactive(), s.groups(),
                s.nanos() / 1_000_000.0, mspt)), false);
        src.sendSuccess(() -> Component.literal("Last siege plan: " + Swarm.lastPlan), false);
        return s.front() + s.pack() + s.siege();
    }

    private static int toggle(CommandSourceStack src, boolean on) {
        Swarm.enabled = on;
        src.sendSuccess(() -> Component.literal("Swarm group AI " + (on ? "on" : "off")), true);
        return 1;
    }

    private static int spawn(CommandSourceStack src, int count) {
        ServerLevel level = src.getLevel();
        var at = src.getPosition();
        int placed = 0;
        for (int i = 0; i < count; i++) {
            double a = i * (Math.PI * 2 / count);
            int x = (int) Math.floor(at.x + Math.cos(a) * 30), z = (int) Math.floor(at.z + Math.sin(a) * 30);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Zombie zombie = EntityType.ZOMBIE.create(level);
            if (zombie == null) continue;
            zombie.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360, 0);
            zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(zombie.blockPosition()), MobSpawnType.EVENT, null);
            zombie.setPersistenceRequired();
            if (level.addFreshEntity(zombie)) placed++;
        }
        int n = placed;
        src.sendSuccess(() -> Component.literal("Spawned " + n + " zombies 30 blocks around you"), true);
        return n;
    }
}
