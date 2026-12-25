package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.ModRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * World-wide list of every Home Block and refractory, so the horde can find the nearest one
 * and the game can tell when an owner has none left. Stored with the overworld.
 */
public class DefenseRegistry extends SavedData {
    private static final String NAME = "alekseyshordes_defenses";
    private static final Factory<DefenseRegistry> FACTORY = new Factory<>(DefenseRegistry::new, DefenseRegistry::load, null);

    public record Entry(ResourceKey<Level> dimension, BlockPos pos, UUID owner, DefenseKind kind) {}

    /** Owner of the blocks the test areas register as zombie targets: nobody, so they never get a horde night. */
    public static final UUID TEST_OWNER = new UUID(0L, 1L);

    private final List<Entry> entries = new ArrayList<>();
    /** Owners who lost: their Home Block and every refractory was destroyed. */
    private final Set<UUID> lost = new HashSet<>();
    /** Where each owner's spawn bed stands. */
    private final Map<UUID, GlobalPos> beds = new HashMap<>();

    public static DefenseRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public List<Entry> entries() { return List.copyOf(entries); }

    public List<Entry> ownedBy(UUID owner) {
        return entries.stream().filter(e -> e.owner().equals(owner)).toList();
    }

    public boolean owns(UUID owner, DefenseKind kind) {
        return entries.stream().anyMatch(e -> e.owner().equals(owner) && e.kind() == kind);
    }

    public boolean hasLost(UUID owner) { return lost.contains(owner); }

    /** This player is out for good: they died in hardcore, without a placed Home Block. */
    public void markLost(UUID owner) {
        if (lost.add(owner)) setDirty();
    }

    public void add(Level level, BlockPos pos, UUID owner, DefenseKind kind) {
        remove(level, pos);
        entries.add(new Entry(level.dimension(), pos.immutable(), owner, kind));
        setDirty();
    }

    public void remove(Level level, BlockPos pos) {
        List<Entry> gone = entries.stream().filter(e -> e.dimension().equals(level.dimension()) && e.pos().equals(pos)).toList();
        if (gone.isEmpty()) return;
        entries.removeAll(gone);
        setDirty();
        // Removing the Home Block removes its spawn bed.
        for (Entry e : gone) {
            if (e.kind().isHome() && level.getServer() != null) removeBed(level.getServer(), e.owner());
        }
    }

    @Nullable
    public GlobalPos bed(UUID owner) { return beds.get(owner); }

    public void setBed(UUID owner, GlobalPos at) {
        beds.put(owner, at);
        setDirty();
    }

    /** Forgets the bed without touching the world. */
    public void forgetBed(UUID owner) {
        if (beds.remove(owner) != null) setDirty();
    }

    /** Takes the owner's spawn bed out of the world. */
    public void removeBed(MinecraftServer server, UUID owner) {
        GlobalPos at = beds.remove(owner);
        if (at == null) return;
        setDirty();
        ServerLevel level = server.getLevel(at.dimension());
        if (level != null && level.getBlockState(at.pos()).is(ModRegistry.SPAWN_BED.get())) level.removeBlock(at.pos(), false);
    }

    /** The nearest standing Home Block or refractory in this dimension, for horde targeting. */
    public Optional<Entry> nearest(Level level, Vec3 from) {
        Entry best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entry e : entries) {
            if (!e.dimension().equals(level.dimension())) continue;
            double d = e.pos().getCenter().distanceToSqr(from);
            if (d < bestDist) { bestDist = d; best = e; }
        }
        return Optional.ofNullable(best);
    }

    /** Called after a defense block was destroyed by damage (not picked up by its owner). */
    public void onDestroyed(ServerLevel level, UUID owner, DefenseKind kind, BlockPos pos) {
        MinecraftServer server = level.getServer();
        int left = ownedBy(owner).size();
        Component name = Component.translatable("block.alekseyshordes." + kind.blockId());
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.alekseyshordes.destroyed", name, left)
                    .withStyle(ChatFormatting.RED));
        }
        if (player != null && kind.isHome() && left > 0) dev.aleksey.hordes.story.Hardcore.warnHomeless(server, dev.aleksey.hordes.director.HordeState.get(server));
        if (left == 0) {
            lost.add(owner);
            setDirty();
            server.getPlayerList().broadcastSystemMessage(Component.translatable("message.alekseyshordes.lost",
                    player != null ? player.getDisplayName() : Component.literal(owner.toString()))
                    .withStyle(ChatFormatting.DARK_RED), false);
            if (player != null) applyLoss(player);
        }
    }

    /** Puts a player who lost into spectator mode. Also called on login. */
    public static void applyLoss(ServerPlayer player) {
        if (player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            player.setGameMode(GameType.SPECTATOR);
            player.sendSystemMessage(Component.translatable("message.alekseyshordes.spectator").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Admin reset, for testing: forget that an owner lost. */
    public void clearLoss(UUID owner) {
        if (lost.remove(owner)) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry e : entries) {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", e.dimension().location().toString());
            t.put("Pos", NbtUtils.writeBlockPos(e.pos()));
            t.putUUID("Owner", e.owner());
            t.putString("Kind", e.kind().id());
            list.add(t);
        }
        tag.put("Entries", list);
        ListTag lostList = new ListTag();
        for (UUID u : lost) lostList.add(NbtUtils.createUUID(u));
        tag.put("Lost", lostList);
        ListTag bedList = new ListTag();
        for (var bed : beds.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", bed.getKey());
            t.putString("Dim", bed.getValue().dimension().location().toString());
            t.put("Pos", NbtUtils.writeBlockPos(bed.getValue().pos()));
            bedList.add(t);
        }
        tag.put("Beds", bedList);
        return tag;
    }

    public static DefenseRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        DefenseRegistry r = new DefenseRegistry();
        for (Tag raw : tag.getList("Entries", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            DefenseKind kind = DefenseKind.byId(t.getString("Kind"));
            @Nullable BlockPos pos = NbtUtils.readBlockPos(t, "Pos").orElse(null);
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
            if (kind == null || pos == null || dim == null || !t.hasUUID("Owner")) continue;
            r.entries.add(new Entry(ResourceKey.create(Registries.DIMENSION, dim), pos, t.getUUID("Owner"), kind));
        }
        for (Tag raw : tag.getList("Lost", Tag.TAG_INT_ARRAY)) r.lost.add(NbtUtils.loadUUID(raw));
        for (Tag raw : tag.getList("Beds", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            @Nullable BlockPos pos = NbtUtils.readBlockPos(t, "Pos").orElse(null);
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
            if (pos == null || dim == null || !t.hasUUID("Owner")) continue;
            r.beds.put(t.getUUID("Owner"), GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), pos));
        }
        return r;
    }
}
