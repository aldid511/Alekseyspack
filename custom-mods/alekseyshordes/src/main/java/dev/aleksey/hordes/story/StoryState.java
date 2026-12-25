package dev.aleksey.hordes.story;

import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** What each player has been through already, and the scouting parties on their way. Stored with the overworld. */
final class StoryState extends SavedData {
    private static final String NAME = "alekseyshordes_story";
    private static final Factory<StoryState> FACTORY = new Factory<>(StoryState::new, StoryState::load, null);

    /** One placed Home Block (first) or refractory: which step its scouting party is at, and the game time that began. */
    static final class Party {
        final UUID owner;
        final BlockPos home;
        final boolean first;
        final double angle;
        Opening.Step step;
        long since;

        Party(UUID owner, BlockPos home, boolean first, double angle, Opening.Step step, long since) {
            this.owner = owner;
            this.home = home;
            this.first = first;
            this.angle = angle;
            this.step = step;
            this.since = since;
        }
    }

    final Set<UUID> opened = new HashSet<>(), nomad = new HashSet<>(), taunted = new HashSet<>();
    final List<Party> parties = new ArrayList<>();

    static StoryState get(MinecraftServer server) {
        var storage = server.overworld().getDataStorage();
        StoryState st = storage.get(FACTORY, NAME);
        if (st != null) return st;
        st = new StoryState();
        // Home Blocks placed before this existed: their owners have begun already.
        for (DefenseRegistry.Entry e : DefenseRegistry.get(server).entries()) if (e.kind().isHome()) st.opened.add(e.owner());
        st.setDirty();
        storage.set(NAME, st);
        return st;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Opened", ids(opened));
        tag.put("Nomad", ids(nomad));
        tag.put("Taunted", ids(taunted));
        ListTag list = new ListTag();
        for (Party p : parties) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", p.owner);
            t.put("Home", NbtUtils.writeBlockPos(p.home));
            t.putBoolean("First", p.first);
            t.putDouble("Angle", p.angle);
            t.putString("Step", p.step.name());
            t.putLong("Since", p.since);
            list.add(t);
        }
        tag.put("Parties", list);
        return tag;
    }

    private static StoryState load(CompoundTag tag, HolderLookup.Provider registries) {
        StoryState s = new StoryState();
        read(tag, "Opened", s.opened);
        read(tag, "Nomad", s.nomad);
        read(tag, "Taunted", s.taunted);
        for (Tag raw : tag.getList("Parties", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            var home = NbtUtils.readBlockPos(t, "Home");
            if (home.isEmpty() || !t.hasUUID("Owner")) continue;
            Opening.Step step;
            try { step = Opening.Step.valueOf(t.getString("Step")); } catch (IllegalArgumentException e) { continue; }
            s.parties.add(new Party(t.getUUID("Owner"), home.get(), t.getBoolean("First"), t.getDouble("Angle"), step, t.getLong("Since")));
        }
        return s;
    }

    private static ListTag ids(Set<UUID> set) {
        ListTag list = new ListTag();
        for (UUID id : set) list.add(NbtUtils.createUUID(id));
        return list;
    }

    private static void read(CompoundTag tag, String key, Set<UUID> into) {
        for (Tag t : tag.getList(key, Tag.TAG_INT_ARRAY)) into.add(NbtUtils.loadUUID(t));
    }
}
