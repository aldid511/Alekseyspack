package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.mob.Lure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The inside of every loot container. The contents roll once, when a player first opens it, and wait in {@link #hidden}:
 * while somebody has the screen open they move into the slots one by one, the best finds last. A searched container that
 * nobody guards fills up again, with less, after the next horde night.
 */
public class SupplyCrateBlockEntity extends RandomizableContainerBlockEntity {
    /** Ticks before the next item shows, by its rarity. */
    private static final int[] SEARCH_TICKS = {6, 8, 14, 22};
    private static final int LOCK_STEP = 10;
    private static final double PICK_RANGE = 4.5;
    /** No restock with a player this close, or this close to a Home Block or refractory. */
    private static final int WATCHED = 40, HOME = 64;

    private record Hidden(ItemStack stack, int rarity) {}

    private NonNullList<ItemStack> items;
    private final List<Hidden> hidden = new ArrayList<>();
    private boolean rolled, placed, restocked;
    /** An ordinary container that holds only a little. */
    private boolean scraps;
    /** A skyscraper box or the prize of a climb: more in it. */
    private boolean bonus;
    /** A second pool on top of its own, for boxes in blocked rooms; empty for most. */
    private String extra = "";
    private static final double BONUS = 1.6;
    /** It stands on a random spot of a building, which replaces it each week ({@link LootBuildings}). */
    private boolean spot;
    /** A player stored something in it, so it stays. */
    private boolean kept;
    /** What was found here and is still inside, since it was last opened or closed. */
    @Nullable
    private Map<Item, Integer> found;
    /** Horde week in which it was searched. */
    private int searchedWeek;
    /** Ticks of work left on the lock; -1 = untouched. */
    private int lock = -1;
    @Nullable
    private UUID picker;

    public SupplyCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.SUPPLY_CRATE_BE.get(), pos, state);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
    }

    private LootBlock block() { return (LootBlock) getBlockState().getBlock(); }

    @Override
    public int getContainerSize() { return block().rows() * 9; }

    @Override
    protected NonNullList<ItemStack> getItems() { return items; }

    @Override
    protected void setItems(NonNullList<ItemStack> list) { items = list; }

    @Override
    protected Component getDefaultName() {
        String table = block().table(getBlockState());
        return table.startsWith("supply_crate_") ? Component.translatable("container.alekseyshordes." + table) : block().getName();
    }

    /** Generated and never opened, and nothing put inside. */
    boolean isUntouched() { return !rolled && !placed && items.stream().allMatch(ItemStack::isEmpty); }

    void setScraps() {
        scraps = true;
        setChanged();
    }

    boolean hasBonus() { return bonus; }

    /** The extra pool of a box in a blocked room, or null. */
    String extra() { return extra.isEmpty() ? null : extra; }

    void setBonus() {
        bonus = true;
        setChanged();
    }

    void setExtra(String table) {
        extra = table;
        setChanged();
    }

    void setSpot() {
        spot = true;
        setChanged();
    }

    boolean isSpot() { return spot; }

    boolean wasSearched() { return rolled; }

    boolean isKept() { return kept || placed; }

    /** Before an explosion: what nobody found goes with it. */
    public boolean playersBox() {
        hidden.clear();
        return isKept();
    }

    void empty() {
        hidden.clear();
        items.clear();
    }

    private Map<Item, Integer> count() {
        Map<Item, Integer> n = new HashMap<>();
        for (ItemStack s : items) if (!s.isEmpty()) n.merge(s.getItem(), s.getCount(), Integer::sum);
        return n;
    }

    @Override
    public void startOpen(Player player) {
        if (found == null && !player.level().isClientSide) found = count();
    }

    /** More of something than was found means a player put it there. */
    @Override
    public void stopOpen(Player player) {
        if (found == null || player.level().isClientSide) return;
        if (count().entrySet().stream().anyMatch(e -> e.getValue() > found.getOrDefault(e.getKey(), 0))) {
            kept = true;
            setChanged();
        }
        found = count();
    }

    boolean isScraps() { return scraps; }

    /** The pool it rolls. */
    String table() {
        String own = block().table(getBlockState());
        if (!scraps) return own;
        return switch (own) {
            case "kitchen_cabinet", "fridge", "cooler", "ration_crate" -> "scraps_food";
            case "medicine_cabinet", "medical_chest" -> "scraps_meds";
            case "tool_chest", "parts_crate" -> "scraps_tools";
            case "dresser", "wardrobe", "locker" -> "scraps_clothes";
            default -> "scraps";
        };
    }

    /** Placed by a survival player: rolls once like any other, as an ordinary place, and never restocks. */
    void setPlaced() {
        placed = true;
        setChanged();
    }

    // ---------------------------------------------------------------- opening

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) {
        if (level instanceof ServerLevel sl) {
            roll(sl, inv.player);
            if (inv.player instanceof FakePlayer || LootConfig.SEARCH_SPEED.get() <= 0) revealAll(sl);
            else if (hidden.isEmpty()) finish(sl);
            else sl.scheduleTick(worldPosition, block(), 8);
        }
        int rows = block().rows();
        return LootMenu.open(id, inv, this, rows);
    }

    /** Rolls the contents if that has not happened yet. */
    void roll(ServerLevel sl, @Nullable Player who) {
        if (rolled) return;
        int danger = placed ? 0 : LootDanger.at(sl, worldPosition);
        roll(sl, who, danger);
    }

    private void roll(ServerLevel sl, @Nullable Player who, int danger) {
        if (rolled) return;
        rolled = true;
        searchedWeek = HordeState.get(sl.getServer()).week;
        hidden.clear();
        for (Scavenge.Found f : Scavenge.roll(sl, worldPosition, table(), Math.max(danger, block().minDanger()), who, restocked, bonus ? BONUS : 1)) {
            hidden.add(new Hidden(f.stack(), f.rarity()));
        }
        if (!extra.isEmpty()) for (Scavenge.Found f : Scavenge.roll(sl, worldPosition, extra, danger, who, false, 1)) hidden.add(new Hidden(f.stack(), f.rarity()));
        if (!placed && !restocked) {
            ItemStack piece = dev.aleksey.hordes.atlanta.MapPieces.offer(sl, block().table(getBlockState()), sl.getRandom());
            if (!piece.isEmpty()) hidden.add(new Hidden(piece, 2));
        }
        java.util.Collections.shuffle(hidden, new java.util.Random(sl.getRandom().nextLong()));
        hidden.sort(java.util.Comparator.comparingInt(Hidden::rarity));
        setChanged();
    }

    /** Fills all slots at once as if it stood in a place of this danger (0 to 3). For tests and showcases. */
    public void fillNow(ServerLevel sl, int danger) {
        roll(sl, null, danger);
        revealAll(sl);
    }

    /** Fills all slots at once as if it stood in this structure (or structure template). */
    public void fillNow(ServerLevel sl, ResourceLocation structure) { fillNow(sl, LootDanger.of(sl, structure)); }

    public void fillNow(ServerLevel sl) { fillNow(sl, LootDanger.at(sl, worldPosition)); }

    private void revealAll(ServerLevel sl) {
        while (!hidden.isEmpty() && reveal(sl)) { /* next */ }
        finish(sl);
    }

    /** Moves the next hidden item into a random free slot. False when there is no room. */
    private boolean reveal(ServerLevel sl) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) if (items.get(i).isEmpty()) free.add(i);
        if (free.isEmpty()) return false;
        ItemStack next = hidden.remove(0).stack();
        if (found != null) found.merge(next.getItem(), next.getCount(), Integer::sum);
        items.set(free.get(sl.getRandom().nextInt(free.size())), next);
        setChanged();
        return true;
    }

    private void finish(ServerLevel sl) {
        if (hidden.isEmpty()) block().setLooted(sl, worldPosition, getBlockState(), true);
    }

    /** Items are still hidden: the window shows the search going on. */
    boolean searching() { return rolled && !hidden.isEmpty(); }

    /** One step of searching or of forcing a lock (scheduled block tick). */
    void step(ServerLevel sl) {
        if (picker != null) { pick(sl); return; }
        if (hidden.isEmpty() || !rolled) return;
        List<ServerPlayer> searching = sl.players().stream().filter(p -> p.containerMenu instanceof ChestMenu m && m.getContainer() == this).toList();
        if (searching.isEmpty()) return; // goes on when somebody opens it again
        Hidden next = hidden.get(0);
        if (!reveal(sl)) {
            sl.scheduleTick(worldPosition, block(), 20);
            return;
        }
        if (next.rarity() >= 2) {
            sound(sl, next.rarity() == 3 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, next.rarity() == 3 ? 1.4f : 1.2f);
            Component line = Component.translatable(next.rarity() == 3 ? "message.alekseyshordes.loot.epic" : "message.alekseyshordes.loot.rare", next.stack().getHoverName())
                    .withStyle(next.rarity() == 3 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA);
            searching.forEach(p -> p.displayClientMessage(line, true));
        } else sound(sl, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.35f, 0.8f + sl.getRandom().nextFloat() * 0.5f);
        if (hidden.isEmpty()) finish(sl);
        else {
            double gloves = searching.stream().mapToDouble(dev.aleksey.survival.gear.Worn::searchTime).min().orElse(1);
            sl.scheduleTick(worldPosition, block(), Math.max(1, (int) Math.round(SEARCH_TICKS[hidden.get(0).rarity()] * gloves / LootConfig.SEARCH_SPEED.get())));
        }
    }

    private void sound(ServerLevel sl, SoundEvent s, float volume, float pitch) { sl.playSound(null, worldPosition, s, SoundSource.BLOCKS, volume, pitch); }

    // ---------------------------------------------------------------- locks

    public boolean isLocked() { return !rolled && lock != 0 && block().lockTicks() > 0; }

    /** Starts or goes on working at the lock. It takes a few seconds beside it, and zombies hear it. */
    void forceLock(ServerPlayer player) {
        if (!(level instanceof ServerLevel sl)) return;
        if (picker != null && !picker.equals(player.getUUID()) && sl.getPlayerByUUID(picker) instanceof Player p && canReach(p)) return;
        if (lock < 0) lock = block().lockTicks();
        boolean fresh = picker == null;
        picker = player.getUUID();
        if (!fresh) return;
        if (!dev.aleksey.hordes.swarm.Senses.down(player)) Lure.noise(sl, worldPosition.getCenter(), LootConfig.SAFE_NOISE.get());
        sl.scheduleTick(worldPosition, block(), 1);
    }

    private boolean canReach(Player p) { return p.isAlive() && p.distanceToSqr(worldPosition.getCenter()) < PICK_RANGE * PICK_RANGE; }

    private void pick(ServerLevel sl) {
        if (!(sl.getPlayerByUUID(picker) instanceof ServerPlayer p) || !canReach(p)) {
            picker = null; // the work done so far stays
            return;
        }
        boolean crowbar = p.getMainHandItem().is(dev.aleksey.hordes.melee.Weapon.CROWBAR.item());
        lock = Math.max(0, lock - LOCK_STEP * (crowbar ? LootConfig.CROWBAR.get() : 1));
        setChanged();
        if (lock > 0) {
            int percent = 100 - 100 * lock / block().lockTicks();
            p.displayClientMessage(Component.translatable("message.alekseyshordes.loot.lock", percent).withStyle(ChatFormatting.YELLOW), true);
            sound(sl, SoundEvents.CHAIN_HIT, 1f, 0.6f + sl.getRandom().nextFloat() * 0.3f);
            sl.scheduleTick(worldPosition, block(), LOCK_STEP);
            return;
        }
        picker = null;
        sound(sl, SoundEvents.IRON_DOOR_OPEN, 1f, 0.7f);
        p.displayClientMessage(Component.empty(), true);
        p.openMenu(this);
    }

    // ---------------------------------------------------------------- restock

    /** Random tick of a searched container. */
    void tryRestock(ServerLevel sl) {
        if (placed || spot || LootConfig.RESTOCK.get() <= 0 || !hidden.isEmpty() || HordeState.get(sl.getServer()).week <= searchedWeek) return;
        BlockPos at = worldPosition;
        if (sl.players().stream().anyMatch(p -> !p.isSpectator() && p.blockPosition().closerThan(at, WATCHED))) return;
        if (DefenseRegistry.get(sl.getServer()).entries().stream().anyMatch(e -> e.dimension().equals(sl.dimension()) && e.pos().closerThan(at, HOME))) return;
        restock(sl, true);
    }

    /** Makes it unsearched again. What players left inside stays. */
    public void restock(ServerLevel sl, boolean reduced) {
        rolled = false;
        restocked = reduced;
        lock = -1;
        hidden.clear();
        setChanged();
        block().setLooted(sl, worldPosition, getBlockState(), false);
    }

    void dropAll(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, this);
        hidden.forEach(h -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), h.stack()));
        hidden.clear();
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        rolled = tag.getBoolean("Rolled");
        placed = tag.getBoolean("Placed");
        scraps = tag.getBoolean("Scraps");
        bonus = tag.getBoolean("Bonus");
        extra = tag.getString("Extra");
        spot = tag.getBoolean("Spot");
        kept = tag.getBoolean("Kept");
        restocked = tag.getBoolean("Restocked");
        searchedWeek = tag.getInt("SearchedWeek") + HordeState.weekShift(tag);
        lock = tag.contains("Lock") ? tag.getInt("Lock") : -1;
        hidden.clear();
        for (Tag t : tag.getList("Hidden", Tag.TAG_COMPOUND)) {
            CompoundTag h = (CompoundTag) t;
            ItemStack.parse(registries, h.getCompound("Item")).ifPresent(s -> hidden.add(new Hidden(s, Math.min(3, Math.max(0, h.getInt("Rarity"))))));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putBoolean("Rolled", rolled);
        if (placed) tag.putBoolean("Placed", true);
        if (scraps) tag.putBoolean("Scraps", true);
        if (bonus) tag.putBoolean("Bonus", true);
        if (!extra.isEmpty()) tag.putString("Extra", extra);
        if (spot) tag.putBoolean("Spot", true);
        if (kept) tag.putBoolean("Kept", true);
        if (restocked) tag.putBoolean("Restocked", true);
        if (rolled) tag.putInt("SearchedWeek", searchedWeek);
        tag.putInt(HordeState.CALENDAR_KEY, HordeState.CALENDAR);
        if (lock >= 0) tag.putInt("Lock", lock);
        if (hidden.isEmpty()) return;
        ListTag list = new ListTag();
        for (Hidden h : hidden) {
            CompoundTag t = new CompoundTag();
            t.put("Item", h.stack().save(registries));
            t.putInt("Rarity", h.rarity());
            list.add(t);
        }
        tag.put("Hidden", list);
    }
}
