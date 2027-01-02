package dev.aleksey.survival.world;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.gear.Carrier;
import dev.aleksey.survival.gear.Gear;
import dev.aleksey.survival.gear.GridContents;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Pockets;
import dev.aleksey.survival.gear.WearItem;
import dev.aleksey.survival.gear.WorkBagItem;
import dev.aleksey.survival.gear.Worn;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One piece of clothing or a bag lying in the world with everything in it. Clothes lie flat; backpacks can be pushed
 * and tumble a little (only the picture turns, on the client). Right-click looks into a bag or picks up clothes,
 * sneaking takes the bag.
 */
public final class DroppedGear extends Entity implements Searched {
    /** What it looks like: the piece without its contents. */
    private static final EntityDataAccessor<ItemStack> LOOK = SynchedEntityData.defineId(DroppedGear.class, EntityDataSerializers.ITEM_STACK);
    private static final double REACH = 5, FASTEST = 0.25;

    private final SimpleContainer pieces = new SimpleContainer(PIECES) {
        @Override public int getMaxStackSize() { return 1; }

        @Override
        public void setChanged() {
            if (level().isClientSide) return;
            ItemStack bare = piece().copy();
            bare.remove(Gear.GRID.get());
            bare.remove(Gear.POCKETS.get());
            if (!ItemStack.matches(bare, look())) entityData.set(LOOK, bare);
        }
    };
    private final SimpleContainer loose = new SimpleContainer(0);
    private int age;
    /** Client: how far it has tumbled, and which way it went. */
    public float roll, rollBefore, heading;

    public DroppedGear(EntityType<?> type, Level level) { super(type, level); }

    static boolean is(ItemStack stack) { return stack.getItem() instanceof WearItem || stack.getItem() instanceof WorkBagItem; }

    /** In place of a dropped item, with its speed. False when it stays an item. */
    static boolean replace(ItemEntity item) {
        DroppedGear g = Things.GEAR.get().create(item.level());
        g.setPiece(item.getItem().copy());
        g.moveTo(item.getX(), item.getY(), item.getZ(), item.getRandom().nextFloat() * 360, 0);
        g.setDeltaMovement(item.getDeltaMovement());
        item.setItem(ItemStack.EMPTY);
        item.discard();
        return item.level().addFreshEntity(g);
    }

    public void setPiece(ItemStack stack) { pieces.setItem(slot(stack), stack); }

    private static int slot(ItemStack stack) { return stack.getItem() instanceof WearItem w ? w.wear.place.ordinal() : OTHER; }

    public ItemStack piece() {
        for (ItemStack s : pieces.getItems()) if (!s.isEmpty()) return s;
        return ItemStack.EMPTY;
    }

    public ItemStack look() { return entityData.get(LOOK); }
    /** Backpacks and work bags roll, clothes don't. */
    public boolean round() { return look().getItem() instanceof WearItem w ? w.wear.place == Place.BACK : !look().isEmpty(); }

    @Override public Container pieces() { return pieces; }
    @Override public Container loose() { return loose; }
    @Override public int shown() { return 1 << slot(look()); }
    @Override public boolean reachable(Player p) { return !isRemoved() && p.isAlive() && p.distanceToSqr(this) < REACH * REACH; }

    @Override
    public void closed(Player p) {
        age = 0;
        if (pieces.isEmpty()) discard();
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || p.isSpectator()) return InteractionResult.PASS;
        if (!(p instanceof ServerPlayer sp) || piece().isEmpty()) return InteractionResult.sidedSuccess(level().isClientSide);
        if (Carrier.is(piece()) && !p.isShiftKeyDown()) {
            Searched.open(sp, this, piece().getHoverName());
            sp.displayClientMessage(Component.translatable("message.alekseyssurvival.take_bag"), true);
        } else take(sp);
        return InteractionResult.SUCCESS;
    }

    /** On, where you wear nothing; else into the empty hand or the inventory. */
    public boolean take(ServerPlayer p) {
        ItemStack stack = piece();
        if (stack.isEmpty() || Searched.watched(level(), this)) return false; // gone, or somebody is looking into it
        Place place = stack.getItem() instanceof WearItem w ? w.wear.place : null;
        pieces.clearContent();
        if (place != null && Worn.get(p, place).isEmpty()) Worn.swap(p, place, stack);
        else if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        else if (!p.getInventory().add(stack)) {
            setPiece(stack);
            p.displayClientMessage(Component.translatable("message.alekseyssurvival.no_room"), true);
            return false;
        }
        level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), p.getSoundSource(), 0.8f, 1f);
        discard();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        boolean check = (tickCount + getId()) % 20 == 0;
        Vec3 before = position();
        if (check || !onGround() || getDeltaMovement().horizontalDistanceSqr() > 1e-5) Corpse.fall(this, round() ? 0.85 : 0.5);
        if (level().isClientSide) {
            tumble(position().subtract(before));
            return;
        }
        age++;
        if (!check) return;
        boolean full = !GridContents.of(piece()).isEmpty() || Pockets.stream(piece()).findAny().isPresent();
        if (age > (full ? SurvivalConfig.FULL_BAG_DAYS.get() * 24000 : SurvivalConfig.CLOTHES_MINUTES.get() * 1200) && !Searched.watched(level(), this)) discard();
    }

    private void tumble(Vec3 moved) {
        rollBefore = roll;
        if (!round()) return;
        double far = moved.horizontalDistance();
        if (far > 0.015) {
            heading = (float) Math.toDegrees(Math.atan2(moved.x, moved.z));
            roll += (float) Math.toDegrees(far / 0.3);
        } else roll += (Math.round(roll / 90) * 90 - roll) * 0.3f; // comes to rest on a side
    }

    /** Walking into a backpack pushes it. */
    @Override
    public void playerTouch(Player p) {
        if (level().isClientSide || p.isSpectator() || !round() || !p.getBoundingBox().inflate(0.05).intersects(getBoundingBox())) return;
        Vec3 away = position().subtract(p.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 v = getDeltaMovement().add(away.normalize().scale(0.07));
        double f = v.horizontalDistance() > FASTEST ? FASTEST / v.horizontalDistance() : 1;
        setDeltaMovement(v.x * f, v.y, v.z * f);
        hasImpulse = true;
    }

    @Override public boolean fireImmune() { return true; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean isPickable() { return level().isClientSide; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 48 * 48; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(LOOK, ItemStack.EMPTY); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Pieces", Things.save(pieces, registryAccess()));
        tag.putInt("Age", age);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        Things.load(pieces, tag.getList("Pieces", net.minecraft.nbt.Tag.TAG_COMPOUND), registryAccess());
        age = tag.getInt("Age");
    }
}
