package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BlockHealth;
import dev.aleksey.hordes.breach.BreachDebug;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Test and admin commands (op level 2):
 *   /alekseyshordes defenses              list every Home Block and refractory
 *   /alekseyshordes damage &lt;pos&gt; &lt;amount&gt;  damage one, as the horde would
 *   /alekseyshordes revive &lt;player&gt;       clear a loss and return the player to survival
 *   /alekseyshordes breach debug          show horde routes near you (toggle)
 *   /alekseyshordes breach hp &lt;pos&gt;       hit points left on a block
 */
public final class DefenseCommands {
    private DefenseCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("alekseyshordes")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("defenses").executes(ctx -> {
                    var src = ctx.getSource();
                    var list = DefenseRegistry.get(src.getServer()).entries();
                    src.sendSuccess(() -> Component.literal(list.size() + " defense blocks"), false);
                    for (var e : list) {
                        ServerLevel level = src.getServer().getLevel(e.dimension());
                        String hp = level != null && level.getBlockEntity(e.pos()) instanceof DefenseBlockEntity be
                                ? be.health() + "/" + e.kind().maxHealth() : "unloaded";
                        src.sendSuccess(() -> Component.literal(" " + e.kind().blockId() + " at "
                                + e.pos().toShortString() + " in " + e.dimension().location() + ", " + hp
                                + ", owner " + e.owner()), false);
                    }
                    return list.size();
                }))
                .then(Commands.literal("damage")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(ctx -> {
                                    BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                    if (!(ctx.getSource().getLevel().getBlockEntity(pos) instanceof DefenseBlockEntity be)) {
                                        ctx.getSource().sendFailure(Component.literal("No Home Block or refractory there"));
                                        return 0;
                                    }
                                    boolean destroyed = be.damage(amount);
                                    ctx.getSource().sendSuccess(() -> Component.literal(destroyed ? "Destroyed"
                                            : "Health now " + be.health() + "/" + be.kind().maxHealth()), true);
                                    return 1;
                                }))))
                .then(Commands.literal("revive")
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                            DefenseRegistry.get(ctx.getSource().getServer()).clearLoss(player.getUUID());
                            player.setGameMode(GameType.SURVIVAL);
                            ctx.getSource().sendSuccess(() -> Component.literal("Revived " + player.getScoreboardName()), true);
                            return 1;
                        })))
                .then(Commands.literal("breach")
                        .then(Commands.literal("debug").executes(ctx -> {
                            boolean on = BreachDebug.toggle(ctx.getSource().getPlayerOrException());
                            ctx.getSource().sendSuccess(() -> Component.literal("Horde route view " + (on ? "on" : "off")), false);
                            return 1;
                        }))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 128)).executes(ctx -> {
                                    int r = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius");
                                    int n = BlockDamage.clearNear(ctx.getSource().getLevel(), BlockPos.containing(ctx.getSource().getPosition()), r);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Cleared damage on " + n + " blocks."), true);
                                    return n;
                                })))
                        .then(Commands.literal("hp")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(ctx -> {
                                    BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
                                    ServerLevel level = ctx.getSource().getLevel();
                                    int max = BlockHealth.INSTANCE.hp(level.getBlockState(pos));
                                    int left = BlockDamage.remaining(level, pos);
                                    ctx.getSource().sendSuccess(() -> Component.literal(max < 0 ? "Unbreakable"
                                            : "Hit points " + left + "/" + max), false);
                                    return left;
                                })))));
    }
}
