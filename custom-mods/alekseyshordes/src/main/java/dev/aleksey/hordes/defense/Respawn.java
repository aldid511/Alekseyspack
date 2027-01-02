package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.atlanta.AtlantaSpawn;
import dev.aleksey.hordes.story.Hardcore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;

/**
 * Where a player wakes up after dying: on their Spawn Bed; next to the Home Block if the bed is blocked or gone;
 * and without a bed, somewhere random (on the Atlanta map without a Home Block, one of the week's starts) 300 to 800 blocks from where they died, just outside a city, town or other
 * structure. Vanilla and modded beds and respawn anchors never set a spawn point. Creative players and forced spawn
 * points (/spawnpoint) are left alone on respawn.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Respawn {
    private static final String DIED_AT = "alekseyshordes_died_at";
    private static final int MIN = 300, MAX = 800;
    /** Chunks generated at most while looking, so a respawn can't stall the server for long. */
    private static final int MAX_STRUCTURE_CHECKS = 24, MAX_GROUND_CHECKS = 8;

    private Respawn() {}

    /** Sleeping still works; only the spawn point is left as it was. /spawnpoint is forced, so it still works too. */
    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (!event.isForced() && event.getNewSpawn() != null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            var persisted = p.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG);
            BlockPos door = dev.aleksey.hordes.hotzone.arena.Arenas.door(p); // in an arena: near its portal
            persisted.putLong(DIED_AT, door != null ? door.asLong() : p.level().dimension() == Level.OVERWORLD
                    ? p.blockPosition().asLong() : p.server.overworld().getSharedSpawnPos().asLong());
            p.getPersistentData().put(ServerPlayer.PERSISTED_NBT_TAG, persisted);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        DefenseRegistry reg = DefenseRegistry.get(player.server);
        if (reg.hasLost(player.getUUID())) {
            DefenseRegistry.applyLoss(player);
            return;
        }
        if (player.isCreative() || player.isSpectator() || player.isRespawnForced()) return;

        GlobalPos bed = reg.bed(player.getUUID());
        if (bed != null) {
            ServerLevel level = player.server.getLevel(bed.dimension());
            if (level != null) {
                level.getChunkAt(bed.pos());
                if (level.getBlockState(bed.pos()).is(ModRegistry.SPAWN_BED.get()) && open(level, bed.pos().above())) {
                    send(player, level, bed.pos().getX() + 0.5, bed.pos().getY() + SpawnBedBlock.HEIGHT, bed.pos().getZ() + 0.5);
                    return;
                }
            }
            if (nextToHome(player, reg)) return;
        }
        if (AtlantaSpawn.isAtlanta(player.server.overworld()) && !Hardcore.sheltered(player)) {
            var persisted = player.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG);
            AtlantaSpawn.respawn(player, persisted.contains(DIED_AT) ? BlockPos.of(persisted.getLong(DIED_AT)) : null);
            player.sendSystemMessage(Component.translatable("message.alekseyshordes.week_respawn"));
            return;
        }
        BlockPos spot = randomSpot(player);
        if (spot == null) return; // nothing safe found: the world spawn will do
        send(player, player.server.overworld(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        player.sendSystemMessage(Component.translatable("message.alekseyshordes.random_respawn"));
    }

    private static boolean nextToHome(ServerPlayer player, DefenseRegistry reg) {
        for (DefenseRegistry.Entry e : reg.ownedBy(player.getUUID())) {
            ServerLevel level = player.server.getLevel(e.dimension());
            if (!e.kind().isHome() || level == null) continue;
            level.getChunkAt(e.pos());
            for (int r = 1; r <= 4; r++) {
                for (BlockPos p : BlockPos.betweenClosed(e.pos().offset(-r, -2, -r), e.pos().offset(r, 3, r))) {
                    if (!standable(level, p)) continue;
                    send(player, level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                    player.sendSystemMessage(Component.translatable("message.alekseyshordes.bed_blocked"));
                    return true;
                }
            }
        }
        return false;
    }

    private static void send(ServerPlayer player, ServerLevel level, double x, double y, double z) {
        player.teleportTo(level, x, y, z, player.getYRot(), 0f);
    }

    /** Room for a standing player, with nothing harmful in it. */
    private static boolean open(ServerLevel level, BlockPos feet) {
        for (BlockPos p : new BlockPos[] {feet, feet.above()}) {
            var state = level.getBlockState(p);
            if (!state.getCollisionShape(level, p).isEmpty() || !state.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    private static boolean standable(ServerLevel level, BlockPos feet) {
        return open(level, feet) && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP);
    }

    /** A spot on the surface of the overworld, preferably at the edge of a structure. */
    @Nullable
    private static BlockPos randomSpot(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        var persisted = player.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG);
        BlockPos from = persisted.contains(DIED_AT) ? BlockPos.of(persisted.getLong(DIED_AT)) : level.getSharedSpawnPos();
        RandomSource random = player.getRandom();
        int grounds = 0;
        if (AtlantaSpawn.isAtlanta(level)) { // its buildings are not random structure sets; it has its own list
            BlockPos beside = AtlantaSpawn.besideBuilding(level, from, MIN, MAX, random);
            if (beside != null) return beside;
        }

        List<Candidate> candidates = candidates(level, from);
        Collections.shuffle(candidates, new java.util.Random(random.nextLong()));
        for (int i = 0; i < candidates.size() && i < MAX_STRUCTURE_CHECKS && grounds < MAX_GROUND_CHECKS; i++) {
            Candidate c = candidates.get(i);
            BoundingBox box = structureAt(level, c);
            if (box == null) continue;
            // A few blocks outside one side of it.
            int out = 8 + random.nextInt(17);
            int x = box.minX() + random.nextInt(box.getXSpan());
            int z = box.minZ() + random.nextInt(box.getZSpan());
            switch (random.nextInt(4)) {
                case 0 -> x = box.minX() - out;
                case 1 -> x = box.maxX() + out;
                case 2 -> z = box.minZ() - out;
                default -> z = box.maxZ() + out;
            }
            if (!inRange(from, x, z)) continue;
            grounds++;
            BlockPos spot = ground(level, x, z);
            if (spot != null) return spot;
        }
        // No structure in reach (a flat or test world): anywhere dry in the same ring.
        for (int i = 0; i < MAX_GROUND_CHECKS; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = MIN + random.nextInt(MAX - MIN);
            BlockPos spot = ground(level, from.getX() + (int) (Math.cos(angle) * dist), from.getZ() + (int) (Math.sin(angle) * dist));
            if (spot != null) return spot;
        }
        return null;
    }

    private static boolean inRange(BlockPos from, int x, int z) {
        double d = Math.hypot(x - from.getX(), z - from.getZ());
        return d >= MIN && d <= MAX;
    }

    @Nullable
    private static BlockPos ground(ServerLevel level, int x, int z) {
        if (!level.getWorldBorder().isWithinBounds(x, z)) return null;
        level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        BlockPos spot = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        return standable(level, spot) ? spot : null;
    }

    private record Candidate(StructureSet set, ChunkPos chunk) {}

    /** Chunks within reach where a surface structure of ours (or a village) may start. Nothing is generated here. */
    private static List<Candidate> candidates(ServerLevel level, BlockPos from) {
        List<Candidate> found = new ArrayList<>();
        if (!level.structureManager().shouldGenerateStructures()) return found;
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        var sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        int cx = from.getX() >> 4, cz = from.getZ() >> 4, reach = (MAX >> 4) + 8;
        for (var holder : state.possibleStructureSets()) {
            var key = sets.getKey(holder.value());
            if (key == null || !(key.getNamespace().equals(AlekseysHordes.MODID) || key.getPath().equals("villages"))) continue;
            if (!(holder.value().placement() instanceof RandomSpreadStructurePlacement spread)) continue;
            int step = spread.spacing();
            for (int x = cx - reach; x <= cx + reach + step; x += step) {
                for (int z = cz - reach; z <= cz + reach + step; z += step) {
                    ChunkPos chunk = spread.getPotentialStructureChunk(level.getSeed(), x, z);
                    // A structure can reach well past its start chunk, so look a little wider than the ring itself.
                    double d = Math.hypot(chunk.getMiddleBlockX() - from.getX(), chunk.getMiddleBlockZ() - from.getZ());
                    if (d < MIN - 80 || d > MAX + 80 || !spread.isStructureChunk(state, chunk.x, chunk.z)) continue;
                    found.add(new Candidate(holder.value(), chunk));
                }
            }
        }
        return found;
    }

    /** The bounds of the set's structure that really starts in this chunk, if one does. */
    @Nullable
    private static BoundingBox structureAt(ServerLevel level, Candidate c) {
        var chunk = level.getChunk(c.chunk().x, c.chunk().z, ChunkStatus.STRUCTURE_STARTS);
        for (var entry : c.set().structures()) {
            StructureStart start = chunk.getStartForStructure(entry.structure().value());
            if (start != null && start.isValid()) return start.getBoundingBox();
        }
        return null;
    }
}
