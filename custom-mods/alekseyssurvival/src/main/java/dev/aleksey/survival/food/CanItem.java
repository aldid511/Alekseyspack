package dev.aleksey.survival.food;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Canned food. Opening it is part of eating, and any tool or blade you carry does it, at one point of its durability. */
public class CanItem extends Item {
    private static final TagKey<Item> TOOLS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools"));

    public CanItem(Properties props) { super(props); }

    private static boolean opens(ItemStack s) {
        return s.getItem() instanceof TieredItem || s.is(TOOLS) || s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SHOVELS) || s.is(ItemTags.PICKAXES);
    }

    /** What the player carries to open it with, the cheapest first; null = nothing. */
    public static @Nullable ItemStack opener(Player p) {
        ItemStack best = null;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (opens(s) && (best == null || s.getMaxDamage() < best.getMaxDamage())) best = s;
        }
        return best;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 60; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.isCreative() && opener(player) == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.alekseyssurvival.use.no_opener"), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer p && level instanceof ServerLevel sl) {
            ItemStack tool = p.isCreative() ? null : opener(p);
            if (tool != null) tool.hurtAndBreak(1, sl, p, item -> {});
            level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.5f, 1.4f);
        }
        return super.finishUsingItem(stack, level, user);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyssurvival.can").withStyle(ChatFormatting.GRAY));
    }
}
