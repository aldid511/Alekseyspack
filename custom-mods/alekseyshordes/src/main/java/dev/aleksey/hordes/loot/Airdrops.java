package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.mob.WorldPlan;
import dev.aleksey.hordes.mob.WorldSpawner;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Supply drops between horde nights: on some mornings a crate lands 150 to 300 blocks from a player and everybody hears
 * where. It smokes until searched, and a herd waits for whoever comes close. Works in every overworld, superflat too.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Airdrops extends SavedData {
    private static final String NAME = "alekseyshordes_airdrops";
    private static final Factory<Airdrops> FACTORY = new Factory<>(Airdrops::new, Airdrops::load, null);
    private static final int PERIOD = 40, MORNING = 1500, NOON = 7000, NEAR = 150, FAR = 300, HERD_AT = 72, HOME = 100, TRIES = 12;
    /** Days before the week's last day (its horde night, from week 3 on) on which one lands, most important first (airdropsPerWeek takes that many). */
    private static final int[] DAYS = {2, 4, 1, 3, 5};

    private record Drop(BlockPos pos, boolean guarded) {}

    private final List<Drop> drops = new ArrayList<>();
    private long lastDay = -1;

    /** The spot being looked at while its chunk loads. */
    @Nullable
    private static BlockPos candidate;
    private static int triesLeft;

    public static Airdrops get(ServerLevel level) { return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, NAME); }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % PERIOD != 23) return;
        Airdrops data = get(level);
        data.guard(level);
        HordeState st = HordeState.get(level.getServer());
        long day = level.getDayTime() / 24000L, time = level.getDayTime() % 24000L;
        if (triesLeft > 0) data.search(level);
        else if (!st.night && st.enabled && day != data.lastDay && time > MORNING && time < NOON && due(WorldSpawner.daysToNight(level, st)) && !candidates(level).isEmpty()) {
            data.lastDay = day;
            data.setDirty();
            triesLeft = TRIES;
        }
    }

    private static boolean due(long daysToNight) {
        for (int i = 0; i < Math.min(DAYS.length, LootConfig.AIRDROPS.get()); i++) if (DAYS[i] == daysToNight) return true;
        return false;
    }

    private static List<ServerPlayer> candidates(ServerLevel level) { return level.players().stream().filter(p -> !p.isSpectator()).toList(); }

    /** Picks a spot, waits for its chunk, drops the crate there or tries another one. */
    private void search(ServerLevel level) {
        if (candidate != null) {
            BlockPos at = candidate;
            if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) {
                triesLeft--;
                if (triesLeft > 0) return; // still loading
            } else if (land(level, at)) {
                triesLeft = 0;
                candidate = null;
                return;
            }
            candidate = null;
        }
        triesLeft--;
        List<ServerPlayer> players = candidates(level);
        if (triesLeft <= 0 || players.isEmpty()) { triesLeft = 0; return; }
        RandomSource rnd = level.getRandom();
        BlockPos from = players.get(rnd.nextInt(players.size())).blockPosition();
        double angle = rnd.nextDouble() * Math.PI * 2, dist = NEAR + rnd.nextInt(FAR - NEAR + 1);
        BlockPos at = BlockPos.containing(from.getX() + Math.cos(angle) * dist, 0, from.getZ() + Math.sin(angle) * dist);
        if (!level.getWorldBorder().isWithinBounds(at) || DefenseRegistry.get(level.getServer()).entries().stream()
                .anyMatch(e -> e.dimension().equals(level.dimension()) && e.pos().atY(0).closerThan(at, HOME))) return;
        candidate = at;
        ChunkPos chunk = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TicketType.PORTAL, chunk, 2, at); // keeps it loaded for 15 seconds
    }

    /** Puts the crate on the ground in this column and tells everybody. False on water or without room. */
    public boolean land(ServerLevel level, BlockPos column) {
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        BlockState below = level.getBlockState(at.below());
        if (!below.getFluidState().isEmpty() || !below.isFaceSturdy(level, at.below(), Direction.UP) || !level.getBlockState(at).canBeReplaced()
                || level.isOutsideBuildHeight(at)) return false;
        level.setBlock(at, LootRegistry.BLOCKS.get(ContainerType.AIRDROP_CRATE).get().defaultBlockState()
                .setValue(ContainerBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom())), Block.UPDATE_ALL);
        drops.add(new Drop(at, false));
        setDirty();
        for (ServerPlayer p : level.players()) {
            int dist = (int) Math.sqrt(p.blockPosition().atY(0).distSqr(at.atY(0)));
            Direction ns = at.getZ() < p.getZ() ? Direction.NORTH : Direction.SOUTH, ew = at.getX() < p.getX() ? Direction.WEST : Direction.EAST;
            double dx = Math.abs(at.getX() - p.getX()), dz = Math.abs(at.getZ() - p.getZ());
            String where = dx > dz * 2.4 ? ew.getName() : dz > dx * 2.4 ? ns.getName() : ns.getName() + ew.getName();
            p.sendSystemMessage(Component.translatable("message.alekseyshordes.airdrop", dist, Component.translatable("direction.alekseyshordes." + where), at.getX(), at.getZ())
                    .withStyle(ChatFormatting.GOLD));
            p.playNotifySound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.AMBIENT, 1f, 0.6f);
        }
        return true;
    }

    /** The first player to come close meets a herd that heads for the crate. */
    private void guard(ServerLevel level) {
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            if (level.getChunkSource().getChunkNow(d.pos().getX() >> 4, d.pos().getZ() >> 4) == null) continue;
            BlockState s = level.getBlockState(d.pos());
            if (!(s.getBlock() instanceof ContainerBlock c) || c.type != ContainerType.AIRDROP_CRATE || s.getValue(LootBlock.LOOTED)) {
                drops.remove(i);
                setDirty();
                continue;
            }
            if (d.guarded() || HordeState.get(level.getServer()).night) continue;
            ServerPlayer near = candidates(level).stream().filter(p -> p.blockPosition().closerThan(d.pos(), HERD_AT)).findFirst().orElse(null);
            if (near == null) continue;
            // From the far side of the crate, so the player sees them come.
            double dx = d.pos().getX() - near.getX(), dz = d.pos().getZ() - near.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            BlockPos from = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(d.pos().getX() + dx / len * 24, 0, d.pos().getZ() + dz / len * 24));
            WorldSpawner.herd(level, from, WorldPlan.herdSize(HordeState.get(level.getServer()).week), d.pos());
            drops.set(i, new Drop(d.pos(), true));
            setDirty();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        candidate = null;
        triesLeft = 0;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("LastDay", lastDay);
        ListTag list = new ListTag();
        for (Drop d : drops) {
            CompoundTag t = new CompoundTag();
            t.putLong("Pos", d.pos().asLong());
            t.putBoolean("Guarded", d.guarded());
            list.add(t);
        }
        tag.put("Drops", list);
        return tag;
    }

    private static Airdrops load(CompoundTag tag, HolderLookup.Provider registries) {
        Airdrops a = new Airdrops();
        a.lastDay = tag.getLong("LastDay");
        for (Tag t : tag.getList("Drops", Tag.TAG_COMPOUND)) a.drops.add(new Drop(BlockPos.of(((CompoundTag) t).getLong("Pos")), ((CompoundTag) t).getBoolean("Guarded")));
        return a;
    }
}
