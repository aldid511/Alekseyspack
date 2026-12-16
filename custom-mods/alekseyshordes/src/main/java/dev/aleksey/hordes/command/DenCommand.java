package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.aleksey.hordes.den.DenBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /hordeden: builds a Gravewarden den (boss, crater, horde) on the street floor around you. Op level 2. */
public final class DenCommand {
    private DenCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordeden").requires(s -> s.hasPermission(2))
                .then(Commands.literal("arena").executes(c -> {
                    var src = c.getSource();
                    var boss = dev.aleksey.hordes.den.BossArenaMock.build(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()));
                    src.sendSuccess(() -> Component.translatable("message.alekseyshordes.boss_arena_built"), false);
                    return boss == null ? 0 : 1;
                }))
                .executes(c -> {
            var src = c.getSource();
            int n = DenBuilder.build(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()));
            src.sendSuccess(() -> n < 0 ? Component.translatable("message.alekseyshordes.den_nofloor")
                    : Component.translatable("message.alekseyshordes.den_built", n), false);
            return Math.max(n, 0);
        }));
    }
}
