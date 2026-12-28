package dev.aleksey.hordes.melee;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Which part of a zombie a swing was aimed at. Better Combat picks everything in the swing's arc; each of those is
 * checked here against the crosshair: how high it points at that zombie's distance, and whether it points just
 * beside the torso, at an arm. A zombie well off to the side of the crosshair is judged by height alone.
 */
public final class Aim {
    public enum Part {
        HEAD, TORSO, ARM, LEG;

        public double share() {
            return switch (this) {
                case HEAD -> 1;
                case TORSO -> MeleeConfig.TORSO.get();
                case ARM -> MeleeConfig.ARM.get();
                case LEG -> MeleeConfig.LEG.get();
            };
        }

        public String key() {
            return "message.alekseyshordes.melee." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** As shares of the mob's height: legs are below this. */
    private static final double LEG_TOP = 0.38;
    /** The head starts this far under the eyes, the same band TaCZ uses for headshots. */
    private static final double NECK_UNDER_EYES = 0.25;
    /** As shares of the mob's width, from its middle line: the torso ends and the arms end. */
    private static final double TORSO_HALF = 0.42, ARM_END = 0.95;

    private Aim() {}

    public static Part part(Player player, Entity target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.getX() - eye.x, dz = target.getZ() - eye.z;
        double yaw = player.getYHeadRot() * Mth.DEG_TO_RAD;
        double lookX = -Math.sin(yaw), lookZ = Math.cos(yaw);
        double ahead = dx * lookX + dz * lookZ, beside = Math.abs(dx * lookZ - dz * lookX);
        // height of the look line where it reaches the front of the mob
        double reach = Math.max(0, Math.sqrt(dx * dx + dz * dz) - target.getBbWidth() / 2);
        double y = eye.y - reach * Math.tan(Mth.clamp(player.getXRot(), -80f, 80f) * Mth.DEG_TO_RAD);
        double neck = target.getEyeY() - NECK_UNDER_EYES;
        if (y >= neck) return Part.HEAD;
        if (y < target.getY() + target.getBbHeight() * LEG_TOP) return Part.LEG;
        boolean onArm = ahead > 0 && beside > target.getBbWidth() * TORSO_HALF && beside <= target.getBbWidth() * ARM_END;
        return onArm ? Part.ARM : Part.TORSO;
    }
}
