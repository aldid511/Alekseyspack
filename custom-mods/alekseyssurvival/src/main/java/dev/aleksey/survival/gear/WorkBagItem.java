package dev.aleksey.survival.gear;

import dev.aleksey.survival.gear.GridContents.Placed;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A bag in the hotbar for one broad kind of thing. Right-click opens it; what you pick up goes into the matching bag
 * first (Pickup). The two building bags place the chosen block when you right-click a block; sneak and right-click
 * the air to choose the next one.
 */
public class WorkBagItem extends Item implements Carrier {
    /** Opens the inventory screen on the client; set there, so this class loads on a server. */
    public static Runnable openScreen = () -> {};

    public final WorkBag bag;

    public WorkBagItem(WorkBag bag, Properties props) {
        super(props);
        this.bag = bag;
    }

    @Override public int gridWidth() { return bag.width; }
    @Override public int gridHeight() { return bag.height; }
    @Override public boolean takes(ItemStack stack) { return stack.is(bag.takes); }
    @Override public boolean canFitInsideContainerItems() { return false; }

    /** The stack it builds with, or null. */
    public static Placed chosen(ItemStack bag) {
        List<Placed> in = GridContents.of(bag).items().stream().filter(p -> p.stack().getItem() instanceof BlockItem)
                .sorted(java.util.Comparator.comparingInt(p -> p.y() * 100 + p.x())).toList();
        return in.isEmpty() ? null : in.get(Math.floorMod(bag.getOrDefault(Gear.CHOSEN.get(), 0), in.size()));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Placed block = bag.builds ? chosen(ctx.getItemInHand()) : null;
        if (block == null) return InteractionResult.PASS;
        ItemStack one = block.stack().copyWithCount(1);
        var result = one.useOn(new UseOnContext(ctx.getLevel(), ctx.getPlayer(), ctx.getHand(), one,
                new BlockHitResult(ctx.getClickLocation(), ctx.getClickedFace(), ctx.getClickedPos(), ctx.isInside())));
        if (one.isEmpty() && !ctx.getLevel().isClientSide) {
            Grid grid = new Grid(ctx.getItemInHand());
            grid.take(block, 1);
            grid.save(ctx.getItemInHand());
        }
        return result;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (bag.builds && player.isSecondaryUseActive()) {
            stack.set(Gear.CHOSEN.get(), stack.getOrDefault(Gear.CHOSEN.get(), 0) + 1);
            Placed now = chosen(stack);
            if (level.isClientSide && now != null) player.displayClientMessage(Component.translatable("message.alekseyssurvival.building_with", now.stack().getHoverName()), true);
        } else if (level.isClientSide && hand == InteractionHand.MAIN_HAND) openScreen.run();
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyssurvival." + bag.id).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.alekseyssurvival.bag.room", bag.width * bag.height, GridContents.of(stack).items().size()).withStyle(ChatFormatting.GRAY));
        if (bag.builds) tip.add(Component.translatable("tooltip.alekseyssurvival.bag.builds").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("tooltip.alekseyssurvival.tier", bag.tier).withStyle(ChatFormatting.DARK_GRAY));
    }
}
