package dev.aleksey.survival.world;

import com.mojang.authlib.GameProfile;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.gear.Carrier;
import dev.aleksey.survival.gear.Gear;
import dev.aleksey.survival.gear.Pockets;
import dev.aleksey.survival.gear.Worn;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/**
 * A body on the ground, with what the dead one wore and carried. It is no living thing: no thinking, no pushing, nothing
 * hits it, and once it lies still it costs almost nothing. What a zombie has in its pockets is only rolled when a player
 * opens it, and turns up piece by piece. {@link Corpses} makes them and keeps their number down.
 */
public final class Corpse extends Entity implements Searched, IEntityWithComplexSpawn {
    /** Item ids of what it wears, by place: how a dead player looks. */
    private static final EntityDataAccessor<String> WEARS = SynchedEntityData.defineId(Corpse.class, EntityDataSerializers.STRING);
    private static final double REACH = 5;
    private static final int REVEAL = 9, EMPTY_TICKS = 600;

    private ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE);
    /** What the drawn model needs to look right (wool color and the like); empty for zombies. */
    private CompoundTag look = new CompoundTag();
    /** A dead player's name and id, for the skin. */
    private @Nullable GameProfile player;
    private float wide = 1.2f, high = 0.4f;
    /** Client: it lay here before we came. */
    public boolean lying;

    private final SimpleContainer pieces = new SimpleContainer(PIECES) {
        @Override
        public void setItem(int slot, ItemStack stack) {
            super.setItem(slot, stack);
            spill(stack);
        }

        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() { looks(); }
    };
    private SimpleContainer loose = new SimpleContainer(9);
    private final List<ItemStack> hidden = new ArrayList<>();
    /** What the horde mod wants to know when it is searched; gone once that has happened. */
    private @Nullable CompoundTag unsearched;
    /** A player's things: it stays as long as something is in it. */
    private boolean kept;
    private boolean opened;
    /** Ticks it has been lying here, or since it was last closed. */
    private int age;
    private int reveal;

    public Corpse(EntityType<?> type, Level level) { super(type, level); }

    /** A body for this dead one, not yet in the world. Items that find no room stay in the list. */
    static Corpse of(LivingEntity dead, List<ItemStack> items) {
        Corpse c = Things.CORPSE.get().create(dead.level());
        c.type = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType());
        c.wide = Math.clamp(Math.max(dead.getBbHeight() * 0.6f, dead.getBbWidth()), 0.6f, 2.4f);
        c.high = Math.clamp(dead.getBbWidth() * 0.6f, 0.3f, 1.2f);
        c.refreshDimensions();
        c.moveTo(dead.getX(), dead.getY(), dead.getZ(), dead.yBodyRot, 0);
        c.setDeltaMovement(dead.getDeltaMovement().multiply(0.7, 0.7, 0.7));
        if (dead instanceof Player p) {
            c.player = new GameProfile(p.getUUID(), p.getGameProfile().getName());
            c.kept = true;
            c.setCustomName(Component.translatable("container.alekseyssurvival.body_of", p.getGameProfile().getName()));
        } else {
            if (!(dead instanceof Zombie)) c.look = look(dead);
            c.unsearched = SurvivalHooks.get().dead(dead);
            if (dead.hasCustomName()) c.setCustomName(dead.getCustomName());
        }
        List<ItemStack> rest = new ArrayList<>();
        for (ItemStack stack : items) {
            int place = place(stack);
            if (place >= 0 && stack.getCount() == 1 && c.pieces.getItem(place).isEmpty()) c.pieces.setItem(place, stack);
            else rest.add(stack);
        }
        int rows = Math.clamp((rest.size() + (c.unsearched == null ? 8 : 12)) / 9, 1, 6);
        SimpleContainer spilled = c.loose;
        c.loose = new SimpleContainer(rows * 9);
        for (ItemStack stack : spilled.getItems()) if (!stack.isEmpty()) rest.add(stack);
        items.clear();
        for (ItemStack stack : rest) {
            ItemStack left = Things.put(c.loose, stack);
            if (!left.isEmpty()) items.add(left);
        }
        return c;
    }

    void keep() { kept = true; }

    /** Where this is worn, or -1. */
    static int place(ItemStack stack) {
        if (stack.getItem() instanceof dev.aleksey.survival.gear.WearItem w) return w.wear.place.ordinal();
        var worn = net.minecraft.world.item.Equipable.get(stack);
        if (worn != null) for (var place : dev.aleksey.survival.gear.Place.values()) if (place.vanilla == worn.getEquipmentSlot()) return place.ordinal();
        return -1;
    }

    private static CompoundTag look(LivingEntity dead) {
        CompoundTag tag = dead.saveWithoutId(new CompoundTag());
        for (String key : List.of("Pos", "Motion", "Rotation", "UUID", "Health", "DeathTime", "HurtTime", "HurtByTimestamp", "Brain", "attributes", "active_effects", "HandItems", "ArmorItems",
                "body_armor_item", "HandDropChances", "ArmorDropChances", "Inventory", "Items", "Offers", "Gossips", "Passengers", "leash", "Tags", "Fire", "CustomName", "NeoForgeData", "neoforge:attachments", "DeathLootTable")) tag.remove(key);
        return tag;
    }

    /** Clothes keep nothing to themselves here: what is in their pockets lies open to see. */
    private void spill(ItemStack piece) {
        if (!piece.has(Gear.POCKETS.get())) return;
        List<ItemStack> left = new ArrayList<>();
        Pockets.stream(piece).map(ItemStack::copy).toList().forEach(s -> {
            ItemStack over = Things.put(loose, s);
            if (!over.isEmpty()) left.add(over);
        });
        if (left.isEmpty()) piece.remove(Gear.POCKETS.get());
        else piece.set(Gear.POCKETS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(left));
    }

    private void looks() {
        if (level().isClientSide || player == null) return;
        entityData.set(WEARS, pieces.getItems().stream().map(s -> s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).collect(Collectors.joining(",")));
    }

    // ---------------------------------------------------------------- searching

    @Override public Container pieces() { return pieces; }
    @Override public Container loose() { return loose; }
    @Override public int shown() { return (1 << OTHER) - 1; }
    @Override public boolean dresses() { return true; }
    @Override public boolean searching() { return !hidden.isEmpty(); }
    @Override public boolean reachable(Player p) { return !isRemoved() && p.isAlive() && p.distanceToSqr(this) < REACH * REACH; }

    @Override
    public void closed(Player p) { age = 0; }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || p.isSpectator()) return InteractionResult.PASS;
        if (p instanceof ServerPlayer sp) {
            search(sp);
            Searched.open(sp, this, hasCustomName() ? getCustomName() : Component.translatable("container.alekseyssurvival.body"));
            playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.5f, 0.8f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Rolls what is in the pockets, the first time. Clothes are seen at once, the rest is found bit by bit. */
    void search(@Nullable ServerPlayer who) {
        opened = true;
        if (unsearched == null || !(level() instanceof ServerLevel level)) return;
        CompoundTag about = unsearched;
        unsearched = null;
        for (ItemStack stack : SurvivalHooks.get().searchDead(level, blockPosition(), about, who)) {
            int place = place(stack);
            if (place >= 0 && stack.getCount() == 1 && pieces.getItem(place).isEmpty()) pieces.setItem(place, stack);
            else hidden.add(stack);
        }
        reveal = REVEAL;
    }

    /** The next thing turns up: in the backpack or the rig if it wears one, or in a pocket. */
    private void find() {
        ItemStack next = hidden.removeFirst();
        for (var place : new dev.aleksey.survival.gear.Place[] {dev.aleksey.survival.gear.Place.BACK, dev.aleksey.survival.gear.Place.BODY}) {
            ItemStack bag = pieces.getItem(place.ordinal());
            if (!Carrier.is(bag) || random.nextInt(3) == 0) continue;
            next = dev.aleksey.survival.gear.Pickup.into(bag, next);
            if (next.isEmpty()) return;
        }
        next = Things.put(loose, next);
        if (!next.isEmpty()) spawnAtLocation(next);
    }

    /** All of it at once: for tests, and when it goes. */
    public void findAll() {
        search(null);
        while (!hidden.isEmpty()) find();
    }

    boolean isEmpty() { return unsearched == null && hidden.isEmpty() && loose.isEmpty() && pieces.isEmpty(); }
    public boolean isKept() { return kept && !isEmpty(); }
    /** The first to go when there are too many: searched and empty. */
    boolean isDone() { return opened && isEmpty(); }

    // ---------------------------------------------------------------- lying there

    @Override
    public void tick() {
        super.tick();
        boolean check = (tickCount + getId()) % 20 == 0;
        if (check || !onGround() || getDeltaMovement().horizontalDistanceSqr() > 1e-5) fall(this, 0.6);
        if (level().isClientSide) return;
        if (!hidden.isEmpty() && --reveal <= 0) {
            List<? extends Player> at = level().players().stream().filter(p -> p.containerMenu instanceof SearchMenu m && m.what == this).toList();
            double gloves = at.stream().mapToDouble(Worn::searchTime).min().orElse(1);
            reveal = Math.max(1, (int) Math.round(REVEAL * gloves));
            if (!at.isEmpty()) {
                find();
                playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.3f, 0.8f + random.nextFloat() * 0.5f);
            }
        }
        age++;
        if (!check || isKept()) return;
        if (age > (isDone() ? EMPTY_TICKS : SurvivalConfig.BODY_MINUTES.get() * 1200) && !Searched.watched(level(), this)) discard();
    }

    /** Gravity and friction for things that only lie there. */
    static void fall(Entity e, double friction) {
        Vec3 v = e.getDeltaMovement();
        if (e.isInWater() || e.isInLava()) v = new Vec3(v.x * 0.9, Math.max(v.y - 0.01, -0.08), v.z * 0.9);
        else v = v.add(0, -0.04, 0);
        e.setDeltaMovement(v);
        e.move(MoverType.SELF, v);
        double f = e.onGround() ? friction : 0.98;
        v = e.getDeltaMovement();
        e.setDeltaMovement(v.x * f, e.onGround() ? 0 : v.y * 0.98, v.z * f);
    }

    @Override public boolean fireImmune() { return true; }
    @Override public boolean isAttackable() { return false; }
    /** Only the crosshair finds it: bullets, arrows and mobs go over and through. */
    @Override public boolean isPickable() { return level().isClientSide; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }
    @Override public EntityDimensions getDimensions(Pose pose) { return EntityDimensions.scalable(wide, high); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 56 * 56; }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel level) Corpses.added(level, this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (level() instanceof ServerLevel level) Corpses.removed(level, this);
    }

    // ---------------------------------------------------------------- the model (client)

    private @Nullable LivingEntity model;
    private boolean broken;
    public @Nullable LivingEntity model() { return model; }
    public boolean needsModel() { return model == null && !broken; }
    public @Nullable GameProfile player() { return player; }
    public String wears() { return entityData.get(WEARS); }

    public void setModel(@Nullable LivingEntity made) {
        model = made;
        broken = made == null;
    }

    /** The dead mob again, only to be drawn. Null when it can't be made. */
    public @Nullable LivingEntity makeMob() {
        if (!(BuiltInRegistries.ENTITY_TYPE.get(type).create(level()) instanceof LivingEntity mob)) return null;
        if (!look.isEmpty()) mob.load(look);
        mob.setHealth(mob.getMaxHealth());
        return mob;
    }

    // ---------------------------------------------------------------- saving and sending

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(WEARS, ""); }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(type);
        buf.writeNbt(look);
        buf.writeFloat(wide);
        buf.writeFloat(high);
        buf.writeBoolean(tickCount > 40 || age > 40);
        buf.writeBoolean(player != null);
        if (player == null) return;
        buf.writeUUID(player.getId());
        buf.writeUtf(player.getName());
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buf) {
        type = buf.readResourceLocation();
        look = buf.readNbt();
        wide = buf.readFloat();
        high = buf.readFloat();
        lying = buf.readBoolean();
        if (buf.readBoolean()) player = new GameProfile(buf.readUUID(), buf.readUtf());
        refreshDimensions();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        HolderLookup.Provider reg = registryAccess();
        tag.putString("Of", type.toString());
        if (!look.isEmpty()) tag.put("Look", look);
        tag.putFloat("Wide", wide);
        tag.putFloat("High", high);
        if (player != null) {
            tag.putUUID("Player", player.getId());
            tag.putString("PlayerName", player.getName());
        }
        tag.put("Pieces", Things.save(pieces, reg));
        tag.putInt("Rows", loose.getContainerSize() / 9);
        tag.put("Loose", Things.save(loose, reg));
        ListTag list = new ListTag();
        for (ItemStack s : hidden) list.add(s.save(reg));
        tag.put("Hidden", list);
        if (unsearched != null) tag.put("Unsearched", unsearched);
        tag.putBoolean("Kept", kept);
        tag.putBoolean("Opened", opened);
        tag.putInt("Age", age);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        HolderLookup.Provider reg = registryAccess();
        ResourceLocation of = ResourceLocation.tryParse(tag.getString("Of"));
        if (of != null && tag.contains("Of")) type = of;
        look = tag.getCompound("Look");
        if (tag.contains("Wide")) {
            wide = tag.getFloat("Wide");
            high = tag.getFloat("High");
        }
        player = tag.hasUUID("Player") ? new GameProfile(tag.getUUID("Player"), tag.getString("PlayerName")) : null;
        loose = new SimpleContainer(Math.clamp(tag.getInt("Rows"), 1, 6) * 9);
        Things.load(loose, tag.getList("Loose", Tag.TAG_COMPOUND), reg);
        Things.load(pieces, tag.getList("Pieces", Tag.TAG_COMPOUND), reg);
        hidden.clear();
        for (Tag t : tag.getList("Hidden", Tag.TAG_COMPOUND)) ItemStack.parse(reg, t).ifPresent(hidden::add);
        unsearched = tag.contains("Unsearched") ? tag.getCompound("Unsearched") : null;
        kept = tag.getBoolean("Kept");
        opened = tag.getBoolean("Opened");
        age = tag.getInt("Age");
        looks();
        refreshDimensions();
    }
}
