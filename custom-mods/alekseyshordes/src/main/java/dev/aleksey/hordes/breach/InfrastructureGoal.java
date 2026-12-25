package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.director.HordeDirector;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * Zombies attack player-made infrastructure (machines, pipes, cables) when no player is around to chase.
 * They only go for what they can see (a line of sight through transparent blocks: glass, bars, fences) or what is
 * running and loud (a machine that is lit or active is heard through walls). Horde-night mobs ignore it and go for
 * the Home Block. Sensing runs every few seconds per mob, nearest first, so it stays cheap.
 */
public final class InfrastructureGoal extends Goal {
    /** Block tag alekseyshordes:infrastructure: extra blocks that count (vanilla machines). Any modded block entity counts too. */
    public static final TagKey<Block> INFRASTRUCTURE = TagKey.create(Registries.BLOCK, AlekseysHordes.id("infrastructure"));
    private static final int SEE_RANGE = 24, HEAR_RANGE = 24, PLAYER_QUIET = 20, HIT_INTERVAL = 20;

    private record Shared(BlockPos pos, long until) {}
    private static final java.util.Map<String, Shared> SHARED = new java.util.HashMap<>();

    /** The infrastructure block a squadmate already picked, if it still stands. */
    private static BlockPos sharedTarget(ServerLevel level, String squad) {
        Shared sh = SHARED.get(squad);
        if (sh == null) return null;
        if (level.getGameTime() > sh.until() || !isInfrastructure(level.getBlockState(sh.pos()))) {
            SHARED.remove(squad);
            return null;
        }
        return sh.pos();
    }

    private final PathfinderMob mob;
    private int scanIn;
    private BlockPos target;
    private long nextHit;
    private int giveUp;

    public InfrastructureGoal(PathfinderMob mob) {
        this.mob = mob;
        this.scanIn = 20 + mob.getRandom().nextInt(60);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!(mob.level() instanceof ServerLevel level)) return false;
        if (mob.getTarget() != null || dev.aleksey.hordes.swarm.Swarm.isHunting(mob) || mob.getTags().contains(HordeDirector.TAG)) return false;
        if (--scanIn > 0) return false;
        scanIn = 60 + mob.getRandom().nextInt(40);
        // Only when no player is nearby: players near the base are chased instead.
        if (level.getNearestPlayer(mob, PLAYER_QUIET) != null) return false;
        String squad = SquadPlans.squadOf(mob);
        target = squad == null ? null : sharedTarget(level, squad);
        if (target == null) {
            target = find(level);
            if (target != null && squad != null) SHARED.put(squad, new Shared(target, level.getGameTime() + 1200));
        }
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && mob.getTarget() == null && !dev.aleksey.hordes.swarm.Swarm.isHunting(mob) && giveUp < 400
                && mob.level().getBlockState(target).getBlock() != net.minecraft.world.level.block.Blocks.AIR
                && BlockHealth.INSTANCE.hp(mob.level().getBlockState(target)) > 0;
    }

    @Override
    public void start() {
        giveUp = 0;
        nextHit = mob.level().getGameTime() + HIT_INTERVAL;
    }

    @Override
    public void stop() {
        target = null;
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level) || target == null) return;
        giveUp++;
        Vec3 c = Vec3.atCenterOf(target);
        double d2 = mob.distanceToSqr(c);
        if (d2 > 2.6 * 2.6) {
            if (mob.getNavigation().isDone() || giveUp % 20 == 0) mob.getNavigation().moveTo(c.x, c.y, c.z, 1.0);
            return;
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        if (level.getGameTime() >= nextHit) {
            nextHit = level.getGameTime() + HIT_INTERVAL;
            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            float dmg = (float) (mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * DirectorConfig.blockDamageMult());
            if (BlockDamage.hit(level, target, Math.max(1f, dmg))) target = null;
        }
    }

    /** The nearest infrastructure block this mob can see, or a running machine it can hear. */
    private BlockPos find(ServerLevel level) {
        BlockPos here = mob.blockPosition();
        int cr = (SEE_RANGE >> 4) + 1;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        int checks = 0;
        for (int cx = -cr; cx <= cr; cx++) {
            for (int cz = -cr; cz <= cr; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow((here.getX() >> 4) + cx, (here.getZ() >> 4) + cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    double d = p.distSqr(here);
                    if (d >= bestD || d > SEE_RANGE * SEE_RANGE) continue;
                    BlockState st = be.getBlockState();
                    if (!isInfrastructure(st)) continue;
                    if (BlockHealth.INSTANCE.hp(st) <= 0) continue;
                    if (++checks > 12) return best;
                    boolean heard = d <= HEAR_RANGE * HEAR_RANGE && isLoud(st);
                    if (heard || canSee(level, p)) {
                        best = p;
                        bestD = d;
                    }
                }
            }
        }
        return best;
    }

    private static boolean isInfrastructure(BlockState st) {
        if (st.getBlock() instanceof dev.aleksey.hordes.defense.DefenseBlock) return false;
        if (st.is(INFRASTRUCTURE)) return true;
        String ns = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getNamespace();
        return !ns.equals("minecraft") && !ns.equals(AlekseysHordes.MODID);
    }

    /** A machine counts as loud when it is lit or running. */
    private static boolean isLoud(BlockState st) {
        for (var prop : st.getProperties()) {
            if (prop instanceof BooleanProperty b) {
                String n = b.getName();
                if (st.getValue(b) && (n.equals("lit") || n.equals("on") || n.equals("powered") || n.contains("activ") || n.contains("runn")
                        || n.contains("work") || n.contains("process") || n.contains("craft") || n.contains("generat") || n.contains("produc")
                        || n.contains("burn"))) return true;
            }
        }
        return false;
    }

    /** Line of sight from the mob's eyes to the block centre; only opaque full blocks stop it. */
    private boolean canSee(ServerLevel level, BlockPos target) {
        Vec3 from = mob.getEyePosition();
        Vec3 to = Vec3.atCenterOf(target);
        Vec3 dir = to.subtract(from);
        double len = dir.length();
        int steps = (int) Math.ceil(len * 2);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 1; i < steps; i++) {
            Vec3 p = from.add(dir.scale(i / (double) steps));
            m.set(Math.floor(p.x), Math.floor(p.y), Math.floor(p.z));
            if (m.equals(target)) break;
            BlockState s = level.getBlockState(m);
            if (s.canOcclude() && s.isSolidRender(level, m)) return false;
        }
        return true;
    }
}
