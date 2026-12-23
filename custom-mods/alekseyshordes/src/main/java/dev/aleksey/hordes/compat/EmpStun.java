package dev.aleksey.hordes.compat;

import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.den.DenSites;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.mob.GravewardenEntity;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/**
 * A Ballistix EMP near an infested tower: awake tower mobs fall asleep again, the Gravewarden is slowed and weakened
 * for a minute, and the tower sends no raids for three nights. Ballistix is only known by name here, so our mod
 * builds and runs without it.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class EmpStun {
    private EmpStun() {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final double RADIUS = 64;
    /** How close (chunks) the blast must be to a tower's start chunk to stop its raids. */
    private static final int SITE_REACH_CHUNKS = 10;
    private static final int QUIET_NIGHTS = 3;
    private static final int BOSS_TICKS = 1200;

    /** Blasts that just appeared. Their type is set around the moment they join, so it is read a tick later. */
    private static final List<Entity> NEW_BLASTS = new ArrayList<>();

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || event.loadedFromDisk()) return;
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if (type.getNamespace().equals("ballistix") && type.getPath().contains("blast")) NEW_BLASTS.add(event.getEntity());
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (NEW_BLASTS.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        for (Entity blast : List.copyOf(NEW_BLASTS)) {
            if (blast.level() != level || blast.tickCount < 1 && !blast.isRemoved()) continue;
            NEW_BLASTS.remove(blast);
            if (isEmp(blast)) stun(level, blast.blockPosition());
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        NEW_BLASTS.clear();
    }

    private static boolean isEmp(Entity blast) {
        try {
            return blast.getClass().getField("blastId").get(blast) instanceof ResourceLocation id && id.getPath().equals("emp");
        } catch (ReflectiveOperationException e) {
            LOG.warn("Can't read the Ballistix blast type, EMPs will not affect towers: {}", e.toString());
            return false;
        }
    }

    static void stun(ServerLevel level, BlockPos at) {
        int slept = 0;
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(RADIUS), Entity::isAlive)) {
            if (m instanceof GravewardenEntity) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BOSS_TICKS, 1));
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, BOSS_TICKS, 1));
            } else if (m.getTags().contains(Sleepers.TAG_SLEEPER) && !m.getTags().contains(Sleepers.TAG_ASLEEP)) {
                Sleepers.sleep(level, m);
                slept++;
            }
        }
        boolean quiet = false;
        if (level.dimension() == Level.OVERWORLD) {
            ChunkPos site = DenSites.nearestUncleared(level, at);
            if (site != null && site.getChessboardDistance(new ChunkPos(at)) <= SITE_REACH_CHUNKS) {
                HordeState st = HordeState.get(level.getServer());
                st.raidsOffUntil = level.getDayTime() / 24000L + QUIET_NIGHTS;
                st.touch();
                quiet = true;
            }
        }
        LOG.info("EMP at {}: {} tower mobs asleep, raids stopped: {}", at.toShortString(), slept, quiet);
        if (slept == 0 && !quiet) return;
        Component text = Component.literal(quiet ? "The tower goes quiet. It will send no raids for " + QUIET_NIGHTS + " nights."
                : "The EMP puts the sleepers back to sleep.").withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(at, 256)) p.sendSystemMessage(text);
    }
}
