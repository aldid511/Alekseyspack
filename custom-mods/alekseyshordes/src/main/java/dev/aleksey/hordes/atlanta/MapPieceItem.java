package dev.aleksey.hordes.atlanta;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A torn piece of the Atlanta map. Right-click reads it onto the map. */
public class MapPieceItem extends Item {
    public MapPieceItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            int piece = MapPieces.piece(stack);
            MapPieces map = MapPieces.get(p.server);
            if (map.learn(p.server, piece)) {
                stack.shrink(1);
                p.sendSystemMessage(Component.translatable("message.alekseyshordes.map.added", MapPieces.label(piece), Integer.bitCount(map.known()), MapPieces.COUNT,
                        Component.keybind("key.alekseyshordes.map")).withStyle(ChatFormatting.GOLD));
                level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
            } else p.displayClientMessage(Component.translatable("message.alekseyshordes.map.known", MapPieces.label(piece)), true);
            MapPieces.send(p, true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.alekseyshordes.map_piece.tooltip", MapPieces.label(MapPieces.piece(stack))).withStyle(ChatFormatting.GRAY));
    }
}
