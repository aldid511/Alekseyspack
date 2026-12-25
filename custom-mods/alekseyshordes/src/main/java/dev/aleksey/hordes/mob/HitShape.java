package dev.aleksey.hordes.mob;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * The shootable volume of a Blighted zombie: its collision box plus a box that turns with the body and covers the
 * animated model (arms out to the sides, head and hands leaning forward). Only {@link #clip} knows the turn; the
 * AABB fields are the upright box around both.
 */
public final class HitShape extends AABB {
    /** Reach in blocks from the mob's centre, measured from the idle, walk and run animations. */
    private record Reach(double side, double front, double back, double top) {}

    private final AABB core, turned;
    private final double x, z, sin, cos;
    private final Vec3 muzzle;

    private HitShape(AABB around, AABB core, AABB turned, double x, double z, double sin, double cos, Vec3 muzzle) {
        super(around.minX, around.minY, around.minZ, around.maxX, around.maxY, around.maxZ);
        this.core = core;
        this.turned = turned;
        this.x = x;
        this.z = z;
        this.sin = sin;
        this.cos = cos;
        this.muzzle = muzzle;
    }

    private static Reach reach(BlightedKind kind) {
        return switch (kind) {
            case RUNNER -> new Reach(0.5, 0.95, 0.3, 1.95);
            case BRUTE, REGULAR_BRUTE -> new Reach(1.15, 0.9, 0.5, 2.2);
            case REGULAR_RUNNER -> new Reach(0.5, 0.95, 0.3, 1.95);
            case REGULAR_SCREAMER -> new Reach(0.53, 0.55, 0.45, 2.05);
            case ARMORED -> new Reach(0.65, 0.7, 0.3, 2.12);
            case MINER -> new Reach(0.6, 0.8, 0.3, 2.05);
            case SPITTER -> new Reach(0.55, 0.98, 0.3, 1.9);
            case BLOATER -> new Reach(0.73, 0.55, 0.55, 1.86);
            case SCREAMER -> new Reach(0.53, 0.45, 0.65, 2.47);
            case CAPTAIN -> new Reach(0.65, 0.7, 0.3, 2.12);
            case JUGGERNAUT -> new Reach(1.18, 0.95, 0.5, 2.24);
            case STEED -> new Reach(0.55, 1.7, 1.2, 3.2);
            default -> new Reach(0.62, 0.75, 0.3, 2.05); // all walkers
        };
    }

    /** @param box the box TaCZ would use, which may be shifted from the collision box to make up for movement.
     * @param muzzle the shooter's eye, or null if the shooter is unknown. */
    public static AABB of(BlightedZombie zombie, AABB box, Vec3 muzzle) {
        Reach r = reach(zombie.kind());
        Vec3 centre = box.getCenter();
        double yaw = Math.toRadians(zombie.yBodyRot), sin = Math.sin(yaw), cos = Math.cos(yaw);
        // Local axes: x is sideways, z is forward.
        AABB turned = new AABB(-r.side(), box.minY, -r.back(), r.side(), box.minY + r.top(), r.front());
        AABB around = box;
        for (double side : new double[] {turned.minX, turned.maxX}) {
            for (double forward : new double[] {turned.minZ, turned.maxZ}) {
                double px = centre.x + side * cos - forward * sin, pz = centre.z + side * sin + forward * cos;
                around = around.minmax(new AABB(px, turned.minY, pz, px, turned.maxY, pz));
            }
        }
        return new HitShape(around, box, turned, centre.x, centre.z, sin, cos, muzzle);
    }

    @Override
    public Optional<Vec3> clip(Vec3 from, Vec3 to) {
        Vec3 localFrom = toLocal(from);
        if (core.contains(from) || turned.contains(localFrom)) {
            // A piercing bullet whose last tick ended inside has already hit, so only a shot fired from in
            // here (point blank) counts.
            if (muzzle == null || from.distanceToSqr(muzzle) > 1) return Optional.empty();
            // Count the point where the shot passes the body.
            Vec3 dir = to.subtract(from);
            double flat = dir.x * dir.x + dir.z * dir.z;
            double t = flat < 1.0e-6 ? 0 : ((x - from.x) * dir.x + (z - from.z) * dir.z) / flat;
            Vec3 passing = from.add(dir.scale(Math.max(0, Math.min(1, t))));
            return t > 0 && (core.contains(passing) || turned.contains(toLocal(passing))) ? Optional.of(passing) : Optional.empty();
        }
        Optional<Vec3> model = turned.clip(localFrom, toLocal(to)).map(this::toWorld);
        Optional<Vec3> body = core.clip(from, to);
        if (model.isEmpty()) return body;
        if (body.isEmpty() || model.get().distanceToSqr(from) <= body.get().distanceToSqr(from)) return model;
        return body;
    }

    private Vec3 toLocal(Vec3 p) {
        double dx = p.x - x, dz = p.z - z;
        return new Vec3(dx * cos + dz * sin, p.y, -dx * sin + dz * cos);
    }

    private Vec3 toWorld(Vec3 p) {
        return new Vec3(x + p.x * cos - p.z * sin, p.y, z + p.x * sin + p.z * cos);
    }
}
