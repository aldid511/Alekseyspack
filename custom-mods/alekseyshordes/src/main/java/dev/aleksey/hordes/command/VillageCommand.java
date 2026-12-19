package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** /hordevillage: builds houses and a village centred where you stand, on the ground under you. Op level 2. */
public final class VillageCommand {
    private VillageCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordevillage").requires(s -> s.hasPermission(2)).executes(c -> {
            var src = c.getSource();
            BlockPos p = BlockPos.containing(src.getPosition());
            int n = dev.aleksey.hordes.village.VillageFeature.build(src.getLevel(), p.getX(), p.getZ(),
                    src.getLevel().getRandom(), false, 0, 0);
            src.sendSuccess(() -> Component.literal("Village: " + n + " house(s) placed."), false);
            return Math.max(n, 0);
        }));
    }
}
