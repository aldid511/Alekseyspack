package dev.aleksey.hordes.defense;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.story.HomePrompt;
import dev.aleksey.hordes.story.Opening;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Home Block or refractory. Unbreakable by normal means; only horde damage destroys it.
 * Right-click shows its health (the owner of a Home Block gets its screen instead), a repair item heals it, and the
 * owner can pick it up by sneak-right-clicking with an empty hand.
 */
public class DefenseBlock extends Block implements EntityBlock {
    public static final MapCodec<DefenseBlock> CODEC = simpleCodec(p -> new DefenseBlock(DefenseKind.HOME, p));

    /** A Home Block may stand in a cellar this deep, not in a bunker the horde can hardly reach. */
    private static final int MAX_DEPTH = 10;

    private final DefenseKind kind;

    public DefenseBlock(DefenseKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public DefenseKind kind() { return kind; }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DefenseBlockEntity(pos, state);
    }

    /** One Home Block and one of each refractory per player. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Player player = ctx.getPlayer();
        if (player instanceof ServerPlayer sp && ctx.getLevel() instanceof ServerLevel level) {
            DefenseRegistry reg = DefenseRegistry.get(level.getServer());
            if (reg.hasLost(sp.getUUID())) {
                sp.displayClientMessage(Component.literal("Your base was destroyed, so you can't place a new one. (Test worlds: /alekseyshordes revive <player>)")
                        .withStyle(ChatFormatting.RED), true);
                return null;
            }
            if (reg.owns(sp.getUUID(), kind)) {
                sp.displayClientMessage(Component.translatable("message.alekseyshordes.already_placed",
                        getName()).withStyle(ChatFormatting.RED), true);
                return null;
            }
            if (!kind.isHome() && !sp.isCreative() && DirectorConfig.refractoryRange() > 0) {
                BlockPos home = Refractories.home(reg, sp.getUUID(), level.dimension());
                if (home == null || !Refractories.inRange(home, ctx.getClickedPos())) {
                    sp.displayClientMessage((home == null ? Component.translatable("message.alekseyshordes.need_home")
                            : Component.translatable("message.alekseyshordes.out_of_range", DirectorConfig.refractoryRange(),
                                    Refractories.distance(home, ctx.getClickedPos()))).withStyle(ChatFormatting.RED), true);
                    sp.containerMenu.sendAllDataToRemote(); // their own game already took the block out of the hand
                    return null;
                }
            }
            if (kind.isHome() && !sp.isCreative() && tooDeep(level, ctx.getClickedPos())) {
                sp.displayClientMessage(Component.translatable("message.alekseyshordes.too_deep", MAX_DEPTH).withStyle(ChatFormatting.RED), true);
                return null;
            }
            if (kind.isHome() && HomePrompt.askToPlace(sp, ctx)) return null; // placed once they answer
        }
        return defaultBlockState();
    }

    /** Measured from the land as it was generated, so digging a shaft or a pit first does not help. */
    private static boolean tooDeep(ServerLevel level, BlockPos pos) {
        var chunks = level.getChunkSource();
        return pos.getY() < chunks.getGenerator().getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState()) - MAX_DEPTH;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof DefenseBlockEntity be) {
            be.setOwner(player.getUUID());
            be.setHealth(DefenseItemData.health(stack, kind.maxHealth()));
            DefenseRegistry.get(serverLevel.getServer()).add(level, pos, player.getUUID(), kind);
            if (player instanceof ServerPlayer sp) Opening.onPlaced(serverLevel, sp, kind, pos);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(kind.repairTag())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof DefenseBlockEntity be)) return ItemInteractionResult.FAIL;
        if (be.health() >= kind.maxHealth()) {
            player.displayClientMessage(status(be), true);
            return ItemInteractionResult.CONSUME;
        }
        be.repair(kind.repairPerItem());
        if (!player.getAbilities().instabuild) stack.shrink(1);
        player.displayClientMessage(status(be), true);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof DefenseBlockEntity be)) return InteractionResult.PASS;
        if (player.isShiftKeyDown() && player.getUUID().equals(be.owner()) && level instanceof ServerLevel serverLevel) {
            if (kind.isHome() && !player.isCreative() && HordeState.get(serverLevel.getServer()).night) {
                player.displayClientMessage(Component.translatable("message.alekseyshordes.no_move_night").withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            if (!kind.isHome() || !HomeScreen.askToPickUp((ServerPlayer) player, pos)) pickUp(serverLevel, pos, (ServerPlayer) player, be);
            return InteractionResult.CONSUME;
        }
        if (kind.isHome() && player instanceof ServerPlayer sp && sp.getUUID().equals(be.owner()) && HomeScreen.open(sp, pos, false)) {
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(status(be), true);
        return InteractionResult.CONSUME;
    }

    /** Pick up and move. Health is kept on the item so moving can't be used to heal. */
    public void pickUp(ServerLevel level, BlockPos pos, ServerPlayer player, DefenseBlockEntity be) {
        ItemStack drop = new ItemStack(ModRegistry.DEFENSE_ITEMS.get(kind).get());
        DefenseItemData.setHealth(drop, be.health());
        DefenseRegistry.get(level.getServer()).remove(level, pos);
        level.removeBlock(pos, false);
        if (kind.isHome()) HomeRules.give(player, drop);
        else if (!player.addItem(drop)) player.drop(drop, false);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            DefenseRegistry.get(serverLevel.getServer()).remove(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        int hp = DefenseItemData.health(stack, kind.maxHealth());
        tooltip.add(Component.translatable("tooltip.alekseyshordes.health", hp, kind.maxHealth()).withStyle(ChatFormatting.GRAY));
        if (!kind.isHome()) {
            tooltip.add(Component.translatable("tooltip.alekseyshordes.tier", kind.tier()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private Component status(DefenseBlockEntity be) {
        return Component.translatable("message.alekseyshordes.status", getName(), be.health(), kind.maxHealth());
    }
}
