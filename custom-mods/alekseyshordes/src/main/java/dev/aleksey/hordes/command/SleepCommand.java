package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.aleksey.hordes.sleep.Sleepers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * /hordesleep reset: every den sleeper in loaded chunks goes back to sleep (rerun a den test).
 * /hordesleep wake [radius]: wakes sleepers around you. /hordesleep count: how many are asleep. Op level 2.
 */
public final class SleepCommand {
    private SleepCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordesleep").requires(s -> s.hasPermission(2))
                .then(Commands.literal("reset").executes(c -> {
                    int n = Sleepers.sleepAll(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.literal(n + " den mobs are asleep again."), true);
                    return n;
                }))
                .then(Commands.literal("wake")
                        .executes(c -> wake(c.getSource(), 16))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 512))
                                .executes(c -> wake(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))
                .then(Commands.literal("count").executes(c -> {
                    int n = Sleepers.countAsleep(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.literal(n + " den mobs asleep in loaded chunks."), false);
                    return n;
                })));
    }

    private static int wake(CommandSourceStack src, int radius) {
        int n = Sleepers.wakeAll(src.getLevel(), src.getPosition(), radius);
        src.sendSuccess(() -> Component.literal("Woke " + n + " den mobs."), true);
        return n;
    }
}
