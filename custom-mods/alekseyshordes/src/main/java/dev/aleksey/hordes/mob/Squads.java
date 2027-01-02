package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.breach.SquadPlans;
import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * How the Blighted lead a squad (tag ah_squad:&lt;id&gt;). While one lives, the squad shares its breach plans and the leader
 * hangs back behind its regulars, with an armored one walking in front of it. When the last one dies the squad falls back
 * to plain walking dead: no shared plan, and at the walls it digs straight at the base (BreachGoal).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Squads {
    public static final String LEADERLESS = "ah_leaderless";

    private Squads() {}

    private static boolean leader(BlightedZombie z) { return !z.kind().world(); }

    /** These go first themselves: they are the tools of the breach, or the wall the others walk behind. */
    private static boolean hangsBack(BlightedKind kind) {
        return switch (kind) {
            case WALKER, RUNNER, SPITTER, SCREAMER, CAPTAIN -> true;
            default -> false;
        };
    }

    private static List<BlightedZombie> members(ServerLevel level, String squad) {
        return new ArrayList<>(level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), z -> z.isAlive() && z.getTags().contains(squad)));
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof BlightedZombie z && z.level() instanceof ServerLevel level) lost(level, z);
    }

    /** A squad member is going. If it was the last leader, the others lose their head. */
    static void lost(ServerLevel level, BlightedZombie z) {
        String squad = SquadPlans.squadOf(z);
        if (squad == null || !leader(z) || !WorldConfig.LEADERLESS.get()) return;
        List<BlightedZombie> rest = members(level, squad);
        rest.remove(z);
        if (rest.isEmpty() || rest.stream().anyMatch(Squads::leader)) return;
        for (BlightedZombie m : rest) {
            m.addTag(LEADERLESS);
            m.removeEffect(MobEffects.MOVEMENT_SPEED);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 4, 0.2, 0.1, 0.2, 0.01);
        }
        for (int i = 0; i < 6; i++) SquadPlans.drop(level, squad + "#" + i);
        SquadPlans.drop(level, squad);
        level.playSound(null, z.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 2.5f, 0.5f);
        BlightedPowers.fired("leaderless");
    }

    /** Once a second: leaders drift to the back of their squad, armored ones get in front of them. */
    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 13 || !WorldConfig.POWERS.get()) return;
        Map<String, List<BlightedZombie>> squads = new HashMap<>();
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), BlightedZombie::isAlive)) {
            String s = SquadPlans.squadOf(z);
            if (s != null) squads.computeIfAbsent(s, k -> new ArrayList<>()).add(z);
        }
        if (squads.isEmpty()) return;
        List<BlockPos> bases = DefenseRegistry.get(level.getServer()).entries().stream()
                .filter(e -> e.dimension().equals(level.dimension())).map(DefenseRegistry.Entry::pos).toList();
        for (List<BlightedZombie> squad : squads.values()) {
            List<BlightedZombie> leaders = squad.stream().filter(Squads::leader).toList();
            if (leaders.isEmpty()) continue;
            BlockPos goal = goal(leaders.get(0), bases);
            if (goal == null) continue;
            double sum = 0;
            int regulars = 0;
            for (BlightedZombie m : squad) {
                if (!leader(m)) { sum += far(m, goal); regulars++; }
            }
            double crowd = regulars == 0 ? 0 : sum / regulars;
            double covered = Double.NaN; // how far from the goal the foremost leader that wants cover is
            for (BlightedZombie m : leaders) {
                if (!hangsBack(m.kind())) continue;
                double d = far(m, goal);
                if (Double.isNaN(covered) || d < covered) covered = d;
                if (regulars >= 3 && d > 8 && d < crowd) m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1, true, false));
            }
            if (Double.isNaN(covered)) continue;
            for (BlightedZombie m : leaders) {
                if (m.kind() == BlightedKind.ARMORED && far(m, goal) > covered - 2) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25, 1, true, false));
                }
            }
        }
    }

    private static double far(BlightedZombie z, BlockPos goal) { return Math.sqrt(z.blockPosition().distSqr(goal)); }

    /** What the squad is going for: its leader's prey, else the nearest base block. */
    private static BlockPos goal(BlightedZombie leader, List<BlockPos> bases) {
        if (leader.getTarget() != null) return leader.getTarget().blockPosition();
        BlockPos best = null;
        for (BlockPos b : bases) {
            if (best == null || b.distSqr(leader.blockPosition()) < best.distSqr(leader.blockPosition())) best = b;
        }
        return best;
    }
}
