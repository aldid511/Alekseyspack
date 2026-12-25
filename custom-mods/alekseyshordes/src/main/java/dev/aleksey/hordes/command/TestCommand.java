package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.aleksey.hordes.defense.DefenseBlock;
import dev.aleksey.hordes.defense.DefenseRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * For the test areas: /hordetest lure &lt;pos&gt; makes the refractory there a zombie target. Injuries for tests are the
 * Survival mod's /survival injure.
 */
public final class TestCommand {
    private TestCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordetest").requires(s -> s.hasPermission(2))
                .then(Commands.literal("lure").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> lure(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"))))));
    }

    /** A block set by a function is not registered as anyone's base, so zombies ignore it. This makes them want it. */
    private static int lure(CommandSourceStack src, BlockPos pos) {
        if (!(src.getLevel().getBlockState(pos).getBlock() instanceof DefenseBlock block)) {
            src.sendFailure(Component.literal("There is no Home Block or refractory there."));
            return 0;
        }
        DefenseRegistry.get(src.getServer()).add(src.getLevel(), pos, DefenseRegistry.TEST_OWNER, block.kind());
        return 1;
    }
}
