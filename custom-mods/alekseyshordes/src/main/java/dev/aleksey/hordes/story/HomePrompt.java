package dev.aleksey.hordes.story;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseBlock;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.director.HordeState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Two questions about the Home Block: before the first one is placed ("I'm ready" / "Let me prepare, first."), and before
 * it is picked up while a death without it is final. Nothing happens until the answer comes back.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HomePrompt {
    static final String PLACE = "place", PICK_UP = "pick_up";
    private static final double REACH = 10;

    /** An open question. Hit = where the block would go, null when it is about picking up. */
    private record Open(ResourceKey<Level> dimension, BlockPos pos, @Nullable BlockHitResult hit, InteractionHand hand) {}
    private static final Map<UUID, Open> OPEN = new HashMap<>();
    /** The player whose answer is being carried out right now. */
    @Nullable private static UUID accepted;

    private HomePrompt() {}

    /** True if the player is asked first, so the block must not be placed now. */
    public static boolean askToPlace(ServerPlayer player, BlockPlaceContext ctx) {
        if (player.isCreative() || player.getUUID().equals(accepted) || !canAnswer(player) || !Opening.pending(player)) return false;
        BlockPos pos = ctx.getClickedPos();
        // Aimed at the empty space itself, so it lands in the same spot when it is placed for them.
        ask(player, PLACE, new Open(player.level().dimension(), pos, new BlockHitResult(ctx.getClickLocation(), ctx.getClickedFace(), pos, false), ctx.getHand()));
        player.containerMenu.sendAllDataToRemote(); // their own game already took the block out of the hand
        return true;
    }

    /** True if the player is asked first, so the Home Block must stay for now. */
    public static boolean askToPickUp(ServerPlayer player, BlockPos pos) {
        if (player.isCreative() || !HordeState.get(player.server).hardcore || !canAnswer(player)) return false;
        ask(player, PICK_UP, new Open(player.level().dimension(), pos.immutable(), null, InteractionHand.MAIN_HAND));
        return true;
    }

    private static boolean canAnswer(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(StoryPayload.TYPE);
    }

    private static void ask(ServerPlayer player, String what, Open open) {
        OPEN.put(player.getUUID(), open);
        StoryPayload.send(player, StoryPayload.ASK + what, 0);
    }

    static void answer(ServerPlayer player, boolean yes) {
        Open open = OPEN.remove(player.getUUID());
        if (open == null || !yes || !player.isAlive() || player.isSpectator() || player.level().dimension() != open.dimension()
                || player.distanceToSqr(open.pos().getCenter()) > REACH * REACH) return;
        if (open.hit() == null) {
            if (player.level().getBlockEntity(open.pos()) instanceof DefenseBlockEntity be && player.getUUID().equals(be.owner())
                    && be.getBlockState().getBlock() instanceof DefenseBlock block && block.kind().isHome() && !HordeState.get(player.server).night) {
                block.pickUp(player.serverLevel(), open.pos(), player, be);
            }
            return;
        }
        ItemStack stack = player.getItemInHand(open.hand());
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof DefenseBlock block) || !block.kind().isHome()) return;
        accepted = player.getUUID();
        try {
            player.gameMode.useItemOn(player, player.level(), stack, open.hand(), open.hit());
        } finally {
            accepted = null;
        }
        player.containerMenu.broadcastChanges();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { OPEN.remove(event.getEntity().getUUID()); }
}
