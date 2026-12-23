package dev.aleksey.hordes.showcase;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/** What the showcase has built in this world, so the next version can clear it and build again. */
public class ShowcaseState extends SavedData {
    /** One building: template id, where its template origin went and the box it fills. */
    public record Plot(String id, BlockPos origin, BoundingBox box) {}

    private static final Factory<ShowcaseState> FACTORY = new Factory<>(ShowcaseState::new, ShowcaseState::load, null);

    /** Mod version and template list of the last build; empty until the first one. */
    public String stamp = "";
    /** The corner the grid starts from, at ground level. */
    public BlockPos corner;
    public boolean sleepers = false;
    public final List<Plot> plots = new ArrayList<>();

    public static ShowcaseState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "alekseyshordes_showcase");
    }

    private static ShowcaseState load(CompoundTag tag, HolderLookup.Provider reg) {
        ShowcaseState s = new ShowcaseState();
        s.stamp = tag.getString("Stamp");
        if (tag.contains("Corner")) s.corner = BlockPos.of(tag.getLong("Corner"));
        s.sleepers = tag.getBoolean("Sleepers");
        for (Tag t : tag.getList("Plots", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int[] b = c.getIntArray("Box");
            s.plots.add(new Plot(c.getString("Id"), BlockPos.of(c.getLong("Origin")),
                    new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5])));
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        tag.putString("Stamp", stamp);
        if (corner != null) tag.putLong("Corner", corner.asLong());
        tag.putBoolean("Sleepers", sleepers);
        ListTag list = new ListTag();
        for (Plot p : plots) {
            CompoundTag c = new CompoundTag();
            c.putString("Id", p.id());
            c.putLong("Origin", p.origin().asLong());
            BoundingBox b = p.box();
            c.putIntArray("Box", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
            list.add(c);
        }
        tag.put("Plots", list);
        return tag;
    }
}
