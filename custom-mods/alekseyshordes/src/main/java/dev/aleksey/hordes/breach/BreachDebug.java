package dev.aleksey.hordes.breach;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/**
 * Shows planned horde routes to players who turned it on: green sparks for the path,
 * flames on blocks the mob plans to break.
 */
public final class BreachDebug {
    private static final Set<UUID> WATCHERS = new HashSet<>();

    private static final ParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(1f, 0.05f, 0.05f), 1.2f);
    private static final ParticleOptions GREEN = new DustParticleOptions(new org.joml.Vector3f(0.1f, 1f, 0.1f), 1.2f);

    private BreachDebug() {}

    public static boolean toggle(ServerPlayer player) {
        if (WATCHERS.remove(player.getUUID())) return false;
        WATCHERS.add(player.getUUID());
        return true;
    }

    static boolean anyWatching(ServerLevel level, Mob mob) {
        if (WATCHERS.isEmpty() || mob.tickCount % 20 != 0) return false;
        for (ServerPlayer p : level.players()) {
            if (WATCHERS.contains(p.getUUID()) && p.distanceToSqr(mob) < 96 * 96) return true;
        }
        return false;
    }

    static void show(ServerLevel level, Mob mob, BreachPath path, int from) {
        for (ServerPlayer p : level.players()) {
            if (!WATCHERS.contains(p.getUUID()) || p.distanceToSqr(mob) >= 96 * 96) continue;
            for (int i = from; i < path.steps().size(); i++) {
                BreachPath.Step s = path.steps().get(i);
                BlockPos f = s.feet();
                level.sendParticles(p, ParticleTypes.HAPPY_VILLAGER, true, f.getX() + 0.5, f.getY() + 0.2, f.getZ() + 0.5, 1, 0, 0, 0, 0);
                for (BlockPos b : s.breaks()) outline(level, p, b, RED);
            }
            outline(level, p, path.target(), GREEN);
            if (!path.steps().isEmpty()) {
                BlockPos t = path.steps().get(path.steps().size() - 1).feet();
                for (int y = 0; y < 6; y++) {
                    level.sendParticles(p, ParticleTypes.END_ROD, true, t.getX() + 0.5, t.getY() + y * 0.5, t.getZ() + 0.5, 1, 0.1, 0, 0.1, 0);
                }
            }
        }
    }

    /** Draws the 12 edges of a block in the given dust colour: red = block to break, green = the target. */
    private static void outline(ServerLevel level, ServerPlayer p, BlockPos b, ParticleOptions color) {
        for (int i = 0; i <= 2; i++) {
            double o = i * 0.5;
            for (int a = 0; a <= 1; a++) {
                for (int c = 0; c <= 1; c++) {
                    level.sendParticles(p, color, true, b.getX() + o, b.getY() + a, b.getZ() + c, 1, 0, 0, 0, 0);
                    level.sendParticles(p, color, true, b.getX() + a, b.getY() + o, b.getZ() + c, 1, 0, 0, 0, 0);
                    level.sendParticles(p, color, true, b.getX() + a, b.getY() + c, b.getZ() + o, 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
