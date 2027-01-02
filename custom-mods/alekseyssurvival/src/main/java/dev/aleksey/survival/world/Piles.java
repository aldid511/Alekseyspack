package dev.aleksey.survival.world;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Loose items don't stay items: what has lain still for a while goes into a pile with everything around it. Whatever a
 * machine moves or works on is left alone. Explosions drop nothing, but what players kept in a chest ends up in piles.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Piles {
    /** Blocks that work on items lying in or on them, beside every block entity of a tech mod. */
    public static final TagKey<Block> MACHINES = TagKey.create(Registries.BLOCK, AlekseysSurvival.id("moves_items"));
    private static final int REACH = 3, JOIN_SECONDS = 3;

    /** How long an item has lain still. */
    static final class Rest {
        private double x, y, z;
        private CompoundTag data = new CompoundTag();
        private ItemStack stack = ItemStack.EMPTY;
        int seconds;
    }

    private record Blown(BlockPos at, List<ItemStack> things) {}
    private static final Map<ServerLevel, List<Blown>> BLOWN = new WeakHashMap<>();
    private static final List<BlockPos> AROUND = new ArrayList<>();
    static {
        for (BlockPos p : BlockPos.betweenClosed(-REACH, -2, -REACH, REACH, 1, REACH)) AROUND.add(p.immutable());
        AROUND.sort(Comparator.comparingDouble(p -> p.getX() * p.getX() + p.getZ() * p.getZ() + Math.abs(p.getY()) * 0.4));
    }

    private Piles() {}

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.isRemoved() || !(item.level() instanceof ServerLevel level) || item.getClass() != ItemEntity.class) return;
        ItemStack stack = item.getItem();
        if (stack.isEmpty() || item.getAge() > 1000 && item.getAge() >= stack.getEntityLifespan(level) - 2) return; // the copy that /give shows for a moment
        if (DroppedGear.is(stack)) {
            if (SurvivalConfig.GEAR_LIES.get() && !endless(item)) DroppedGear.replace(item);
        } else if (SurvivalConfig.PILES.get() && (item.tickCount + item.getId()) % 20 == 0) second(level, item);
    }

    /** Put there to be looked at: never to be picked up. */
    private static boolean endless(ItemEntity item) { return item.hasPickUpDelay() && item.tickCount > 200 || item.isNoGravity(); }

    /** Once a second for every loose item. */
    public static void second(ServerLevel level, ItemEntity item) {
        Rest rest = item.getData(Things.REST);
        CompoundTag data = item.getPersistentData();
        // a fan that is working on an item counts down in its data
        boolean still = Math.abs(item.getX() - rest.x) < 0.05 && Math.abs(item.getZ() - rest.z) < 0.05 && Math.abs(item.getY() - rest.y) < 0.3
                && data.equals(rest.data) && ItemStack.isSameItemSameComponents(item.getItem(), rest.stack);
        if (!still) {
            rest.x = item.getX();
            rest.y = item.getY();
            rest.z = item.getZ();
            rest.data = data.copy();
            rest.stack = item.getItem().copy();
        }
        rest.seconds = still && !endless(item) && !inMachine(level, item) && SurvivalHooks.get().storable(item.getItem()) ? rest.seconds + 1 : 0;
        if (rest.seconds < JOIN_SECONDS) return;
        boolean due = rest.seconds >= SurvivalConfig.PILE_SECONDS.get();
        for (BlockPos by : AROUND) {
            BlockPos p = item.blockPosition().offset(by);
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof PileEntity pile && pile.room(item.getItem()) && !into(pile, item)) return;
        }
        if (!due || item.isRemoved()) return;
        BlockPos at = spot(level, item.blockPosition());
        if (at == null) {
            rest.seconds = 0;
            item.lifespan = Math.max(item.lifespan, item.getAge() + 6000); // try again later rather than vanish
            return;
        }
        PileEntity pile = make(level, at);
        if (pile == null) return;
        into(pile, item);
        for (ItemEntity other : level.getEntitiesOfClass(ItemEntity.class, item.getBoundingBox().inflate(REACH))) {
            if (other.getClass() == ItemEntity.class && !other.isRemoved() && other.getData(Things.REST).seconds > 0) into(pile, other);
        }
    }

    /** True while something of it is left. */
    private static boolean into(PileEntity pile, ItemEntity item) {
        ItemStack left = pile.add(item.getItem(), item.getOwner() != null || item.getPersistentData().getBoolean(PileEntity.KEPT));
        if (left.isEmpty()) {
            item.setItem(ItemStack.EMPTY);
            item.discard();
            return false;
        }
        item.setItem(left);
        return true;
    }

    /** In, on or under something that takes items or moves them. */
    private static boolean inMachine(ServerLevel level, ItemEntity item) {
        BlockPos at = item.blockPosition();
        for (BlockPos p : new BlockPos[] {at, item.getOnPos(), at.below()}) {
            if (level.getBlockState(p).is(MACHINES)) return true;
            BlockEntity be = level.getBlockEntity(p);
            if (be == null || be instanceof PileEntity) continue;
            if (be instanceof HopperBlockEntity) return true;
            String from = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).getNamespace();
            if (!from.equals("minecraft") && !from.startsWith("alekseys") && !(be instanceof RandomizableContainerBlockEntity)) return true;
        }
        return false;
    }

    /** The nearest empty spot on a full block; from the surface of water, the bottom. */
    static @Nullable BlockPos spot(ServerLevel level, BlockPos around) {
        for (BlockPos by : AROUND) if (free(level, around.offset(by))) return around.offset(by);
        BlockPos.MutableBlockPos down = around.mutable();
        for (int i = 0; i < 40 && level.getBlockState(down).canBeReplaced(); i++, down.move(Direction.DOWN)) if (free(level, down)) return down.immutable();
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) return false;
        BlockState state = level.getBlockState(pos);
        var fluid = state.getFluidState();
        return state.canBeReplaced() && !state.hasBlockEntity() && (fluid.isEmpty() || fluid.is(FluidTags.WATER)) && PileBlock.stands(level, pos);
    }

    static @Nullable PileEntity make(ServerLevel level, BlockPos at) {
        level.setBlock(at, Things.PILE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(level.random.nextInt(4)))
                .setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(at).isSource() && level.getFluidState(at).is(FluidTags.WATER)), 3);
        level.scheduleTick(at, Things.PILE.get(), PileEntity.CHECK);
        return level.getBlockEntity(at) instanceof PileEntity pile ? pile : null;
    }

    // ---------------------------------------------------------------- explosions

    /** Before the blocks go: saves what players kept in chests and boxes. What nobody had found is lost with the building. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        var how = event.getExplosion().getBlockInteraction();
        if (!SurvivalConfig.BLASTS_DROP_NOTHING.get() || !(event.getLevel() instanceof ServerLevel level)
                || how != Explosion.BlockInteraction.DESTROY && how != Explosion.BlockInteraction.DESTROY_WITH_DECAY) return;
        for (BlockPos pos : event.getAffectedBlocks()) {
            if (!(level.getBlockEntity(pos) instanceof BaseContainerBlockEntity box)) continue;
            if (box instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null) {
                r.setLootTable(null);
                continue;
            }
            List<ItemStack> things = new ArrayList<>();
            boolean save = SurvivalHooks.get().playersBox(box);
            for (int i = 0; i < box.getContainerSize(); i++) {
                ItemStack s = box.removeItemNoUpdate(i);
                if (save && !s.isEmpty()) things.add(s);
            }
            if (!things.isEmpty()) BLOWN.computeIfAbsent(level, l -> new ArrayList<>()).add(new Blown(pos.immutable(), things));
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) { if (event.getLevel() instanceof ServerLevel level) settle(level); }

    /** After the blast, when the ground is what it is now. */
    public static void settle(ServerLevel level) {
        List<Blown> all = BLOWN.remove(level);
        if (all == null) return;
        for (Blown b : all) {
            PileEntity pile = null;
            for (ItemStack s : b.things) {
                ItemStack left = s;
                for (int tries = 0; tries < 3 && !left.isEmpty(); tries++) {
                    if (pile == null || !pile.room(left)) {
                        BlockPos at = spot(level, b.at);
                        pile = at == null ? null : make(level, at);
                    }
                    if (pile == null) break;
                    left = pile.add(left, true);
                }
                if (left.isEmpty()) continue;
                ItemEntity item = new ItemEntity(level, b.at.getX() + 0.5, b.at.getY() + 0.5, b.at.getZ() + 0.5, left);
                item.getPersistentData().putBoolean(PileEntity.KEPT, true);
                level.addFreshEntity(item);
            }
        }
    }
}
