package dev.aleksey.hordes.repair;

import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BlockHealth;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Repair kit. Crouch + right-click air opens its inventory. Right-click a block to repair the 3x3 of
 * blocks around it on the face you clicked, using the blocks' own items from the kit's inventory:
 * one item restores one whole block's worth of hit points (partial use is remembered per material).
 */
public class RepairKitItem extends Item {
    private static final int COOLDOWN_TICKS = 10;
    private static final String CREDIT = "RepairCredit";

    private final RepairTier tier;

    public RepairKitItem(RepairTier tier, Properties props) {
        super(props);
        this.tier = tier;
    }

    public RepairTier tier() { return tier; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> RepairKitMenu.create(id, inv, hand, tier), stack.getHoverName()));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ItemStack kit = ctx.getItemInHand();
        Direction face = ctx.getClickedFace();
        BlockPos center = ctx.getClickedPos();
        if (level.getBlockState(center).getBlock() instanceof dev.aleksey.hordes.defense.TurretWreck) {
            return dev.aleksey.hordes.defense.TurretWreck.repair(level, center, player, tier) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }

        NonNullList<ItemStack> items = NonNullList.withSize(tier.slots(), ItemStack.EMPTY);
        kit.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        CompoundTag credit = kit.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(CREDIT);

        int repaired = 0;
        RepairTier tooLow = null;
        Item missing = null;
        for (BlockPos pos : plane(center, face)) {
            float damage = BlockDamage.damageAt(level, pos);
            if (damage <= 0) continue;
            BlockState state = level.getBlockState(pos);
            int hp = BlockHealth.INSTANCE.hp(state);
            if (hp <= 0) continue;
            if (hp > tier.maxHp()) {
                RepairTier need = RepairTier.needed(hp);
                if (tooLow == null || need.ordinal() > tooLow.ordinal()) tooLow = need;
                continue;
            }
            Item material = state.getBlock().asItem();
            if (material == Items.AIR) continue;
            String key = BuiltInRegistries.ITEM.getKey(material).toString();
            float needed = damage / hp; // in items
            float have = credit.getFloat(key);
            while (have < needed && takeOne(items, material)) have += 1f;
            float use = Math.min(have, needed);
            if (use <= 0) { missing = material; continue; }
            BlockDamage.repair(level, pos, use * hp);
            have -= use;
            if (have > 0.0001f) credit.putFloat(key, have); else credit.remove(key);
            repaired++;
            if (use < needed) missing = material;
        }

        if (repaired > 0) {
            kit.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            CompoundTag custom = kit.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            custom.put(CREDIT, credit);
            kit.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
            level.playSound(null, center, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4f, 1.4f);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        if (tooLow != null) {
            hint(player, Component.translatable("message.alekseyshordes.repair.tier_too_low",
                    Component.translatable("item.alekseyshordes." + tooLow.itemId())));
        } else if (missing != null) {
            hint(player, Component.translatable("message.alekseyshordes.repair.missing", missing.getDescription()));
        }
        return repaired > 0 ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /** Small grey message just above the hotbar and XP bar; it fades out by itself. */
    private static void hint(Player player, Component text) {
        player.displayClientMessage(text.copy().withStyle(ChatFormatting.GRAY), true);
    }

    private static boolean takeOne(NonNullList<ItemStack> items, Item material) {
        for (ItemStack s : items) {
            if (s.is(material)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    /** The 3x3 of blocks around center, in the plane of the clicked face. */
    private static List<BlockPos> plane(BlockPos center, Direction face) {
        Direction.Axis axis = face.getAxis();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        java.util.ArrayList<BlockPos> out = new java.util.ArrayList<>(9);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                switch (axis) {
                    case X -> m.set(center.getX(), center.getY() + a, center.getZ() + b);
                    case Y -> m.set(center.getX() + a, center.getY(), center.getZ() + b);
                    default -> m.set(center.getX() + a, center.getY() + b, center.getZ());
                }
                out.add(m.immutable());
            }
        }
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String max = tier.maxHp() == Integer.MAX_VALUE ? "∞" : String.valueOf(tier.maxHp());
        tooltip.add(Component.translatable("tooltip.alekseyshordes.repair.max_hp", max).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.alekseyshordes.repair.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
