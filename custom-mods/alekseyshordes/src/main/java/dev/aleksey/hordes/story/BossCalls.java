package dev.aleksey.hordes.story;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The boss speaks to a player twice before the first horde night: the Nomad call from the evening a week before it, only
 * without a Home Block, and the taunt on the evening before it, for everybody. Always at night and only in a safe place:
 * a roof overhead, no zombie near that sees them, standing still or going to bed. Until then red text sends them inside, and a night
 * that passes without it is made up for on the next one. First the groans with their flashes, then the scene.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BossCalls {
    private static final int EVENING = 12500, LAST_CALL = 22500;
    /** Days before the first horde night on which the Nomad call can come. */
    private static final int NOMAD_FROM = 7, NOMAD_TO = 2;
    private static final double QUIET_RADIUS = 16, STILL = 1.5;
    /** Seconds to stand still, between two reminders to get inside, between groans, and how many groans. */
    private static final int STILL_SECONDS = 5, REMIND = 90, GROAN_EVERY = 4, GROANS = 3;
    /** Seconds for which nobody falls asleep after a scene began. */
    private static final int LISTEN = 40;

    private enum Call { NOMAD, TAUNT }

    /** One player, forgotten when they leave: where they stood, for how long, and the call that is playing. */
    private static final class Watch {
        Vec3 at = Vec3.ZERO;
        int still, sinceReminder = REMIND, playing = -1;
        double angle;
        boolean inBed;
        @Nullable Call call;
    }
    private static final Map<UUID, Watch> WATCHED = new HashMap<>();

    private BossCalls() {}

    /** The call this player should get tonight, or null. */
    @Nullable
    private static Call due(ServerPlayer p, HordeState st) {
        if (!st.story || !st.enabled || st.night || st.week > NightPlan.FIRST_WEEK || p.isSpectator() || p.level().dimension() != Level.OVERWORLD
                || DefenseRegistry.get(p.server).hasLost(p.getUUID())) return null;
        long time = p.level().getDayTime(), days = st.nightDay - time / 24000L, tod = time % 24000L;
        if (tod < EVENING || tod > LAST_CALL) return null;
        StoryState story = StoryState.get(p.server);
        if (days == 1) return story.taunted.contains(p.getUUID()) ? null : Call.TAUNT;
        if (days < NOMAD_TO || days > NOMAD_FROM || story.nomad.contains(p.getUUID()) || Hardcore.sheltered(p)) return null;
        return Call.NOMAD;
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 11) return;
        HordeState st = HordeState.get(level.getServer());
        for (ServerPlayer p : level.players()) {
            Watch w = WATCHED.computeIfAbsent(p.getUUID(), id -> new Watch());
            if (w.playing >= 0) {
                play(level, p, w);
                continue;
            }
            Call call = due(p, st);
            if (call == null) continue;
            w.still = p.position().distanceToSqr(w.at) < STILL * STILL ? w.still + 1 : 0;
            if (w.still == 0) w.at = p.position();
            boolean inside = !level.canSeeSky(BlockPos.containing(p.getEyePosition()));
            if (inside && (w.still >= STILL_SECONDS || w.inBed) && quiet(level, p)) {
                w.call = call;
                w.playing = 0;
                w.angle = Opening.epicenter(level, p.blockPosition());
                play(level, p, w);
            } else if (!inside && ++w.sinceReminder >= REMIND) {
                w.sinceReminder = 0;
                RedText.show(p, "message.alekseyshordes.get_inside");
            }
            w.inBed = false;
        }
    }

    /** One second of a call: the groans, then the scene, then time to listen. */
    private static void play(ServerLevel level, ServerPlayer p, Watch w) {
        int second = w.playing++;
        if (w.call != null && second < GROANS * GROAN_EVERY) {
            if (second % GROAN_EVERY == 0) StoryPayload.send(p, StoryPayload.GROAN, w.angle);
        } else if (w.call != null) {
            StoryState story = StoryState.get(level.getServer());
            (w.call == Call.NOMAD ? story.nomad : story.taunted).add(p.getUUID());
            story.setDirty();
            StoryPayload.send(p, StoryPayload.SCENE + (w.call == Call.NOMAD ? "nomad" : Hardcore.sheltered(p) ? "taunt" : "stillrunning"), w.angle);
            w.call = null;
        } else if (second > GROANS * GROAN_EVERY + LISTEN) WATCHED.remove(p.getUUID());
    }

    /** No zombie near that can see them. One behind a wall does not count, or a walker outside could cost them the only evening for the taunt. */
    private static boolean quiet(ServerLevel level, ServerPlayer p) {
        return level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(QUIET_RADIUS),
                m -> m instanceof Enemy && m.isAlive() && !Sleepers.isInactive(m) && m.hasLineOfSight(p)).isEmpty();
    }

    /** Sleeping would skip the night and the call with it. Lying down counts as standing still, so it comes right away. */
    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent event) {
        ServerPlayer p = event.getEntity();
        if (event.getProblem() != null) return;
        Watch w = WATCHED.get(p.getUUID());
        boolean playing = w != null && w.playing >= 0;
        if (!playing && due(p, HordeState.get(p.server)) == null) return;
        if (!playing) WATCHED.computeIfAbsent(p.getUUID(), id -> new Watch()).inBed = true;
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        p.displayClientMessage(Component.translatable("message.alekseyshordes.cant_sleep").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { WATCHED.remove(event.getEntity().getUUID()); }
}
