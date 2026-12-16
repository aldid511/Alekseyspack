package dev.aleksey.prestige;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import dev.aleksey.prestige.data.PlayerPrestige;
import dev.aleksey.prestige.data.PrestigeData;
import dev.aleksey.prestige.net.PrestigeSync;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Test commands for phase 1 (operators only): add XP, set the current tier, reset. */
@EventBusSubscriber(modid = AlekseysPrestige.MODID)
public final class PrestigeCommands {
    private PrestigeCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("prestige")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("addxp")
                        .then(Commands.argument("amount", LongArgumentType.longArg(1))
                                .executes(ctx -> {
                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                    return edit(ctx.getSource(), p -> p.addXp(amount), "Added " + amount + " prestige XP.");
                                })))
                .then(Commands.literal("settier")
                        .then(Commands.argument("tier", IntegerArgumentType.integer(1, 20))
                                .executes(ctx -> {
                                    int tier = IntegerArgumentType.getInteger(ctx, "tier");
                                    return edit(ctx.getSource(), p -> {
                                        p.currentTier = tier;
                                        p.highestTier = Math.max(p.highestTier, tier);
                                    }, "Quest tier set to " + tier + ".");
                                })))
                .then(Commands.literal("reset")
                        .executes(ctx -> edit(ctx.getSource(), p -> {
                            p.xp = 0;
                            p.pendingPoints = 0;
                            p.rank = 0;
                            p.points = 0;
                            p.highestTier = 0;
                            p.currentTier = 1;
                        }, "Prestige data reset."))));
    }

    private static int edit(CommandSourceStack source, java.util.function.Consumer<PlayerPrestige> change, String message)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PrestigeData data = PrestigeData.get(source.getServer());
        change.accept(data.of(player.getUUID()));
        data.setDirty();
        PrestigeSync.send(player);
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
}
