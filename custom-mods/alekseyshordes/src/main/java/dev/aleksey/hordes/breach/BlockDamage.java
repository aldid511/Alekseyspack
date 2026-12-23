package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Damage the horde has done to world blocks. Saved with each dimension and never fades:
 * a damaged block stays damaged until it is repaired (repair kit) or replaced.
 * If the block at a position changes, its old damage is dropped.
 */
public final class BlockDamage extends SavedData {
    private static final String NAME = AlekseysHordes.MODID + "_block_damage";
    private static final Factory<BlockDamage> FACTORY = new Factory<>(BlockDamage::new, BlockDamage::load, null);
    /** Clients drop crack overlays after 20 s without an update, so damaged blocks near players get re-sent. */
    private static final int CRACK_REFRESH_TICKS = 300;
    private static final double CRACK_RANGE = 48;

    private record Entry(Block block, float damage) {}

    private final Map<Long, Entry> damage = new HashMap<>();

    private static BlockDamage get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Damage done to the block at pos, 0 if none (or if the block changed since). */
    public static float damageAt(ServerLevel level, BlockPos pos) {
        BlockDamage data = get(level);
        Entry e = data.damage.get(pos.asLong());
        if (e == null) return 0;
        if (e.block() != level.getBlockState(pos).getBlock()) {
            data.damage.remove(pos.asLong());
            data.setDirty();
            return 0;
        }
        return e.damage();
    }

    /** Hits a block. Returns true if it broke. */
    public static boolean hit(ServerLevel level, BlockPos pos, float amount) {
        BlockState state = level.getBlockState(pos);
        int hp = BlockHealth.INSTANCE.hp(state);
        if (hp <= 0) return hp == 0;
        BlockDamage data = get(level);
        float done = damageAt(level, pos) + amount;
        long key = pos.asLong();
        if (done >= hp) {
            data.damage.remove(key);
            data.setDirty();
            level.destroyBlockProgress(breakerId(pos), pos, -1);
            // Turrets are switched off and can be repaired; everything else is gone.
            if (!dev.aleksey.hordes.defense.TurretWreck.disable(level, pos, state)) level.destroyBlock(pos, false);
            return true;
        }
        data.damage.put(key, new Entry(state.getBlock(), done));
        data.setDirty();
        level.destroyBlockProgress(breakerId(pos), pos, stage(done, hp));
        // Feedback every hit: the block's own hit sound and a few chips, louder as it weakens.
        level.playSound(null, pos, state.getSoundType().getHitSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 0.7f);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4 + (int) (done / hp * 8), 0.3, 0.3, 0.3, 0.05);
        return false;
    }

    /**
     * Splash damage (acid, explosions): like {@link #hit}, but it skips floor-like blocks, ones with open air above and
     * solid ground below, so splashes do not leave crack marks all over the ground and fort floors.
     */
    public static boolean splash(ServerLevel level, BlockPos pos, float amount) {
        BlockPos up = pos.above();
        if (level.getBlockState(up).getCollisionShape(level, up).isEmpty() && solidAt(level, pos.below())) return false;
        return hit(level, pos, amount);
    }

    private static boolean solidAt(ServerLevel level, BlockPos p) {
        return !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** Removes all damage within {@code radius} blocks of {@code center} (cleans up stray cracks). Returns how many blocks were reset. */
    public static int clearNear(ServerLevel level, BlockPos center, int radius) {
        BlockDamage data = get(level);
        int n = 0;
        var it = data.damage.entrySet().iterator();
        while (it.hasNext()) {
            var me = it.next();
            BlockPos pos = BlockPos.of(me.getKey());
            if (pos.distSqr(center) > (double) radius * radius) continue;
            level.destroyBlockProgress(breakerId(pos), pos, -1);
            it.remove();
            n++;
        }
        if (n > 0) data.setDirty();
        return n;
    }

    /** Repairs up to {@code amount} hit points. Returns the hit points actually restored. */
    public static float repair(ServerLevel level, BlockPos pos, float amount) {
        float done = damageAt(level, pos);
        if (done <= 0 || amount <= 0) return 0;
        BlockDamage data = get(level);
        float restored = Math.min(done, amount);
        float left = done - restored;
        int hp = BlockHealth.INSTANCE.hp(level.getBlockState(pos));
        if (left <= 0.001f) {
            data.damage.remove(pos.asLong());
            level.destroyBlockProgress(breakerId(pos), pos, -1);
        } else {
            data.damage.put(pos.asLong(), new Entry(level.getBlockState(pos).getBlock(), left));
            level.destroyBlockProgress(breakerId(pos), pos, stage(left, hp));
        }
        data.setDirty();
        return restored;
    }

    /** Hit points left on a block. 0 for open blocks, -1 for unbreakable ones. */
    public static int remaining(ServerLevel level, BlockPos pos) {
        int hp = BlockHealth.INSTANCE.hp(level.getBlockState(pos));
        if (hp <= 0) return hp;
        return Math.max(0, Math.round(hp - damageAt(level, pos)));
    }

    private static int stage(float done, int hp) {
        return Math.max(0, Math.min(9, (int) (done / hp * 10)));
    }

    private static int breakerId(BlockPos pos) {
        // Any id that is not a real entity; negative ids never are.
        // Mix all bits: the low bits of a packed position only hold y and z, so blocks side by side along x shared an id
        // and the client kept just one crack overlay for them (the older one vanished).
        long h = pos.asLong() * -7046029254386353131L;
        return -1 - (int) ((h >>> 34) & 0x3fffffff);
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID)
    public static final class Events {
        @SubscribeEvent
        public static void onTick(ServerTickEvent.Post event) {
            if (event.getServer().getTickCount() % CRACK_REFRESH_TICKS != 0) return;
            for (ServerLevel level : event.getServer().getAllLevels()) {
                if (level.players().isEmpty()) continue;
                BlockDamage data = get(level);
                Iterator<Map.Entry<Long, Entry>> it = data.damage.entrySet().iterator();
                while (it.hasNext()) {
                    var me = it.next();
                    BlockPos pos = BlockPos.of(me.getKey());
                    if (!level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() != me.getValue().block()) {
                        it.remove();
                        data.setDirty();
                        continue;
                    }
                    if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, CRACK_RANGE, false) == null) continue;
                    int hp = BlockHealth.INSTANCE.hp(state);
                    if (hp > 0) level.destroyBlockProgress(breakerId(pos), pos, stage(me.getValue().damage(), hp));
                }
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (var me : damage.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.putLong("Pos", me.getKey());
            t.putString("Block", BuiltInRegistries.BLOCK.getKey(me.getValue().block()).toString());
            t.putFloat("Damage", me.getValue().damage());
            list.add(t);
        }
        tag.put("Blocks", list);
        return tag;
    }

    private static BlockDamage load(CompoundTag tag, HolderLookup.Provider registries) {
        BlockDamage data = new BlockDamage();
        for (Tag raw : tag.getList("Blocks", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation id = ResourceLocation.tryParse(t.getString("Block"));
            if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) continue;
            data.damage.put(t.getLong("Pos"), new Entry(BuiltInRegistries.BLOCK.get(id), t.getFloat("Damage")));
        }
        return data;
    }
}
