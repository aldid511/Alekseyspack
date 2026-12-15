package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.aleksey.hordes.kit.Kits;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /hordekit <tier 1-5> [armor|all]: same loadout as the dev kit items. Op level 2. */
public final class KitCommand {
    private KitCommand() {}

    private static int run(CommandSourceStack src, int tier, boolean all) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Kits.apply(src.getPlayerOrException(), tier, all);
        src.sendSuccess(() -> Component.translatable("message.alekseyshordes.kit_equipped", tier), false);
        return 1;
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordekit").requires(s -> s.hasPermission(2))
                .then(Commands.argument("tier", IntegerArgumentType.integer(1, Kits.MAX_TIER))
                        .executes(c -> run(c.getSource(), IntegerArgumentType.getInteger(c, "tier"), true))
                        .then(Commands.literal("all").executes(c -> run(c.getSource(), IntegerArgumentType.getInteger(c, "tier"), true)))
                        .then(Commands.literal("armor").executes(c -> run(c.getSource(), IntegerArgumentType.getInteger(c, "tier"), false)))));
    }
}
