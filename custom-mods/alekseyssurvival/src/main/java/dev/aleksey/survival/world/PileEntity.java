package dev.aleksey.survival.world;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.world.PileBlock.Look;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What lies in a pile. */
public final class PileEntity extends BlockEntity implements Searched {
    static final int CHECK = 1200;
    /** On an item that falls out of a pile with a player's things. */
    static final String KEPT = "as_kept";

    private final SimpleContainer loose = new SimpleContainer(27) {
        @Override public void setChanged() { PileEntity.this.setChanged(); }
    };
    private final SimpleContainer pieces = new SimpleContainer(PIECES);
    /** Something in it was dropped by a player, or came out of a chest: it stays. */
    private boolean kept;
    /** Game time of the last change by anyone. */
    private long since;

    public PileEntity(BlockPos pos, BlockState state) { super(Things.PILE_ENTITY.get(), pos, state); }

    Component title() { return Component.translatable("container.alekseyssurvival.pile." + getBlockState().getValue(PileBlock.LOOK).getSerializedName()); }

    /** Adds what fits and returns the rest. */
    ItemStack add(ItemStack stack, boolean keep) {
        ItemStack left = Things.put(loose, stack);
        if (left.getCount() == stack.getCount()) return left;
        kept |= keep;
        since = level.getGameTime();
        look();
        return left;
    }

    boolean room(ItemStack stack) { return loose.canAddItem(stack); }

    private void look() {
        int[] score = new int[Look.values().length];
        for (ItemStack s : loose.getItems()) if (!s.isEmpty()) {
            Look l = lookOf(s);
            score[l.ordinal()] += l == Look.WEAPONS ? 3 : 1;
        }
        int best = 0;
        for (int i = 1; i < score.length; i++) if (score[i] > score[best]) best = i;
        BlockState now = getBlockState().setValue(PileBlock.LOOK, Look.values()[best]);
        if (now != getBlockState()) level.setBlock(worldPosition, now, 2);
    }

    private static boolean tagged(ItemStack s, String... tags) {
        for (String t : tags) if (s.is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", t)))) return true;
        return false;
    }

    static Look lookOf(ItemStack s) {
        Item item = s.getItem();
        String from = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        if (SurvivalHooks.get().gun(s) || from.equals("tacz")) return Look.WEAPONS;
        boolean ordinary = from.equals("minecraft") || from.equals("farmersdelight") || from.startsWith("alekseys");
        if (item instanceof BlockItem b) {
            if (!ordinary && b.getBlock() instanceof EntityBlock) return Look.INDUSTRIAL;
            SoundType sound = b.getBlock().defaultBlockState().getSoundType();
            if (sound == SoundType.WOOD || sound == SoundType.BAMBOO_WOOD || sound == SoundType.CHERRY_WOOD || sound == SoundType.NETHER_WOOD || sound == SoundType.LADDER) return Look.WOOD;
            if (sound == SoundType.METAL || sound == SoundType.COPPER || sound == SoundType.ANVIL || sound == SoundType.CHAIN || sound == SoundType.NETHERITE_BLOCK || sound == SoundType.LANTERN) return Look.METAL;
            return sound == SoundType.WOOL || sound == SoundType.CROP ? Look.BAG : Look.RUBBLE;
        }
        if (item == Items.STICK || tagged(s, "rods/wooden", "dusts/wood")) return Look.WOOD;
        if (tagged(s, "ingots", "nuggets", "plates", "rods", "wires", "gears", "storage_blocks")) return Look.METAL;
        if (tagged(s, "raw_materials", "ores", "dusts", "gems")) return Look.RUBBLE;
        return ordinary || s.getFoodProperties(null) != null || Corpse.place(s) >= 0 ? Look.BAG : Look.INDUSTRIAL;
    }

    /** Now and then: gone when empty, or when it is junk that nobody touched for days. */
    void check(ServerLevel level) {
        boolean old = !kept && level.getGameTime() - since > SurvivalConfig.JUNK_DAYS.get() * 24000L;
        if ((old || loose.isEmpty()) && !Searched.watched(level, this)) {
            trash();
            return;
        }
        level.scheduleTick(worldPosition, getBlockState().getBlock(), CHECK);
    }

    void spill() {
        if (!(level instanceof ServerLevel)) return;
        for (ItemStack s : loose.removeAllItems()) {
            ItemEntity item = new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.1, worldPosition.getZ() + 0.5, s, 0, 0, 0);
            if (kept) item.getPersistentData().putBoolean(KEPT, true);
            level.addFreshEntity(item);
        }
    }

    @Override public Container pieces() { return pieces; }
    @Override public Container loose() { return loose; }
    @Override public boolean trashable() { return true; }
    @Override public boolean reachable(Player p) { return !isRemoved() && p.canInteractWithBlock(worldPosition, 4); }

    @Override
    public void trash() {
        loose.clearContent();
        if (level != null) level.removeBlock(worldPosition, false);
    }

    @Override
    public void closed(Player p) {
        if (isRemoved() || level == null) return;
        since = level.getGameTime();
        if (loose.isEmpty()) trash();
        else look();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("Loose", Things.save(loose, reg));
        tag.putBoolean("Kept", kept);
        tag.putLong("Since", since);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        loose.getItems().clear();
        Things.load(loose, tag.getList("Loose", Tag.TAG_COMPOUND), reg);
        kept = tag.getBoolean("Kept");
        since = tag.getLong("Since");
    }
}
