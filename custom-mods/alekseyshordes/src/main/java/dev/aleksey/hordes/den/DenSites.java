package dev.aleksey.hordes.den;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.landmark.CityGround;
import dev.aleksey.hordes.mob.ArenaBounds;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.GravewardenEntity;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Den skyscrapers in the overworld: in some of the cities, none within 1,500 blocks of 0, 0 (structure set
 * alekseyshordes:dens). The template carries markers for the boss spot and two arena corners; when a player comes
 * near, the Gravewarden is spawned there. Den mobs gain strength with the current H tier. Killing the boss clears the
 * den, which stops its raiding parties ({@link DenRaids}).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class DenSites extends SavedData {
    private static final String CORE = "ah_den_core", CORNER = "ah_den_corner", BOSS = "ah_den_boss", SCALED = "ah_den_scaled";
    /** Persistent data key on the boss: the chunk of its den core. */
    private static final String SITE = "ah_den_site";
    private static final String NAME = "alekseyshordes_dens";
    private static final Factory<DenSites> FACTORY = new Factory<>(DenSites::new, DenSites::load, null);
    private static final double BOSS_RANGE = 96;
    /** A den reaches 70 blocks from its start chunk, so a core this close to a site chunk belongs to it. */
    private static final int SITE_REACH_CHUNKS = 8;

    public static final ResourceKey<StructureSet> DENS = ResourceKey.create(Registries.STRUCTURE_SET, AlekseysHordes.id("dens"));
    private static final TagKey<Biome> HAS_DEN = TagKey.create(Registries.BIOME, AlekseysHordes.id("has_den"));

    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, AlekseysHordes.MODID);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<DenPlacement>> SPREAD =
            PLACEMENTS.register("den_spread", DenSites::spreadType);

    private static StructurePlacementType<DenPlacement> spreadType() { return () -> DenPlacement.CODEC; }

    public static void register(IEventBus modBus) { PLACEMENTS.register(modBus); }

    /** Start chunks of cleared dens. */
    private final Set<Long> cleared = new HashSet<>();

    public static DenSites get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public boolean isCleared(ChunkPos site) { return cleared.contains(site.toLong()); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("Cleared", new ArrayList<>(cleared));
        return tag;
    }

    private static DenSites load(CompoundTag tag, HolderLookup.Provider registries) {
        DenSites d = new DenSites();
        for (long l : tag.getLongArray("Cleared")) d.cleared.add(l);
        return d;
    }

    // ---- where dens are -----------------------------------------------------------------------------------

    /**
     * The uncleared den site nearest to a position, worked out from the seed without loading chunks. The biome is
     * sampled the way the generator does it, so sites in oceans or mountains (where no den is built) are left out.
     */
    @Nullable
    public static ChunkPos nearestUncleared(ServerLevel level, BlockPos from) {
        if (level.getChunkSource().getGenerator() instanceof AtlantaGenerator) { // the fixed map has one, in the middle of Atlanta
            ChunkPos tower = AtlantaPlaces.get().tower();
            return tower == null || get(level.getServer()).isCleared(tower) ? null : tower;
        }
        StructureSet set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(DENS);
        if (set == null || !(set.placement() instanceof DenPlacement place)) return null;
        DenSites sites = get(level.getServer());
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        ChunkPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                ChunkPos c = place.getPotentialStructureChunk(level.getSeed(), cx + dx * place.spacing(), cz + dz * place.spacing());
                if (!place.farEnough(c.x, c.z) || !place.hasTower(level.getSeed(), c) || sites.isCleared(c)) continue;
                double d = Math.pow(c.x - cx, 2) + Math.pow(c.z - cz, 2);
                if (d >= bestD || !CityGround.accepts(level.getSeed(), c, level.getChunkSource().randomState()) || !denBiome(level, c)) continue;
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    private static boolean denBiome(ServerLevel level, ChunkPos c) {
        var gen = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int x = c.getMinBlockX(), z = c.getMinBlockZ();
        int y = gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, random);
        return gen.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, random.sampler()).is(HAS_DEN);
    }

    // ---- boss and mobs ------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 40 != 11) return;
        for (var p : level.players()) {
            if (p.isSpectator()) continue;
            for (Marker core : level.getEntitiesOfClass(Marker.class, p.getBoundingBox().inflate(BOSS_RANGE, 200, BOSS_RANGE),
                    m -> m.getTags().contains(CORE))) spawnBoss(level, core);
        }
    }

    private static void spawnBoss(ServerLevel level, Marker core) {
        List<Marker> corners = level.getEntitiesOfClass(Marker.class, new AABB(core.blockPosition()).inflate(64, 4, 64),
                m -> m.getTags().contains(CORNER));
        if (corners.size() < 2) return; // the rest of the den is still loading
        GravewardenEntity boss = ModEntities.GRAVEWARDEN.get().create(level);
        if (boss == null) return;
        BlockPos a = corners.get(0).blockPosition(), b = corners.get(1).blockPosition();
        boss.moveTo(core.getX(), core.getY(), core.getZ(), 0f, 0f);
        boss.setPersistenceRequired();
        boss.setArena(new ArenaBounds(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()), a.getY(), 9, a.getY() - 6, a.getY() + 9));
        boss.addTag(BOSS);
        boss.getPersistentData().putLong(SITE, siteOf(level, core.blockPosition()).toLong());
        level.addFreshEntity(boss);
        corners.forEach(Entity::discard);
        core.discard();
    }

    /** The den start chunk a position belongs to (its own chunk when the den was placed by hand). */
    private static ChunkPos siteOf(ServerLevel level, BlockPos pos) {
        ChunkPos here = new ChunkPos(pos);
        ChunkPos site = nearestUncleared(level, pos);
        return site != null && site.getChessboardDistance(here) <= SITE_REACH_CHUNKS ? site : here;
    }

    /** Dens follow the current H tier up to H5 (never the endless drift): +25% health per tier above H3. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof BlightedZombie z)) return;
        if (!z.getTags().contains(Sleepers.TAG_SLEEPER) || z.getTags().contains(SCALED)) return;
        z.addTag(SCALED);
        int above = NightPlan.tier(HordeState.get(level.getServer()).week) - 3;
        var hp = z.getAttribute(Attributes.MAX_HEALTH);
        if (above <= 0 || hp == null) return;
        hp.addPermanentModifier(new AttributeModifier(AlekseysHordes.id("den_tier_health"), 0.25 * above, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        z.setHealth(z.getMaxHealth());
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof GravewardenEntity boss) || !(boss.level() instanceof ServerLevel level)
                || !boss.getTags().contains(BOSS)) return;
        DenSites sites = get(level.getServer());
        sites.cleared.add(boss.getPersistentData().getLong(SITE));
        sites.setDirty();
        dev.aleksey.hordes.director.Milestones.towerCleared(level.getServer(), sites.cleared.size());
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                "The infested tower has fallen silent. It will send no more raiding parties.").withStyle(ChatFormatting.GREEN), false);
    }
}
