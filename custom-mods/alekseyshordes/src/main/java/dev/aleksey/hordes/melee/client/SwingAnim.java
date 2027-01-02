package dev.aleksey.hordes.melee.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.hordes.melee.Family;
import dev.aleksey.hordes.melee.Melee;
import dev.aleksey.hordes.melee.SwingPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * Our own swing animations, two poses per family: drawn back, and where the blow ends. Everything between is blended.
 * Arm angles in degrees, for the right arm; the left is mirrored. Two-handed families move the other arm along.
 */
public final class SwingAnim {
    /** Ticks the arm takes back to rest after the blow. */
    private static final float BACK = 6f;

    /** back, blow: arm x, y, z (third person). handBack, handBlow: move x, y, z in blocks, turn x, y, z in degrees (first person). */
    private record Moves(float[] back, float[] blow, float[] handBack, float[] handBlow, boolean bothHands) {}

    private static final Map<Family, Moves> MOVES = Map.of(
            Family.KNIFE, new Moves(new float[] {35, 10, 15}, new float[] {-95, -15, 0},
                    new float[] {-.08f, .02f, .08f, 5, 0, 0}, new float[] {-.28f, .14f, -.5f, -65, 0, 5}, false),
            Family.BLADE, new Moves(new float[] {-85, 55, 0}, new float[] {-70, -65, 0},
                    new float[] {-.02f, .12f, -.05f, 5, -20, -30}, new float[] {-.75f, .02f, -.3f, -45, 40, 65}, false),
            Family.CLUB, new Moves(new float[] {-150, 25, 10}, new float[] {-40, -40, 0},
                    new float[] {.1f, .28f, .12f, 30, 0, -20}, new float[] {-.5f, -.1f, -.4f, -75, 15, 30}, false),
            Family.HEAVY, new Moves(new float[] {-175, -15, 0}, new float[] {-35, -20, 0},
                    new float[] {-.12f, .38f, .18f, 45, 0, 0}, new float[] {-.38f, -.2f, -.45f, -90, 0, 12}, true),
            Family.SPEAR, new Moves(new float[] {-25, 15, 0}, new float[] {-90, -15, 0},
                    new float[] {-.06f, .06f, .12f, -45, 0, 0}, new float[] {-.28f, .16f, -.75f, -78, 0, 0}, true));

    private static final class State {
        int what;
        float since;
        /** Blades cut from alternating sides, the first from the right. */
        boolean mirrored = true;
    }

    private static final Map<Integer, State> STATES = new HashMap<>();

    private SwingAnim() {}

    static void clear() { STATES.clear(); }

    private static float now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : (mc.level.getGameTime() % 1_000_000) + mc.getTimer().getGameTimeDeltaPartialTick(false);
    }

    static void set(int player, int what) {
        if (what == SwingPayload.CANCEL) {
            STATES.remove(player);
            return;
        }
        State st = STATES.computeIfAbsent(player, k -> new State());
        if (what == SwingPayload.PRESS) st.mirrored = !st.mirrored;
        st.what = what;
        st.since = now();
    }

    /** How far the arm is between rest, drawn back and the blow: {share of back, share of blow}, or null at rest. */
    private static float[] phase(Player player, Family family) {
        State st = STATES.get(player.getId());
        if (st == null || family == null) return null;
        float t = now() - st.since;
        if (t < 0 || t > 1200) return null;
        int hold = family.get().hold().get(), windup = Math.max(1, family.get().windup().get());
        if (st.what == SwingPayload.PRESS) {
            float s = Mth.clamp(t / hold, 0f, 1f);
            // a full draw trembles a little
            return new float[] {1 - (1 - s) * (1 - s) + (s >= 1 ? 0.03f * Mth.sin(t * 1.6f) : 0), 0};
        }
        if (t < windup) {
            float s = t / windup;
            s *= s;
            return new float[] {1 - s, s};
        }
        float s = (t - windup) / BACK;
        if (s >= 1) return null;
        s = s * s * (3 - 2 * s);
        return new float[] {0, 1 - s};
    }

    private static boolean mirrored(Player player, Family family) {
        State st = STATES.get(player.getId());
        return family == Family.BLADE && st != null && st.mirrored;
    }

    /** Third person, after the vanilla pose (mixin/SwingPoseMixin). */
    public static void pose(Player player, HumanoidModel<?> model) {
        Family family = Melee.family(player.getMainHandItem());
        float[] p = phase(player, family);
        if (p == null) return;
        Moves m = MOVES.get(family);
        boolean right = player.getMainArm() == HumanoidArm.RIGHT, flip = mirrored(player, family);
        ModelPart main = right ? model.rightArm : model.leftArm, other = right ? model.leftArm : model.rightArm;
        float side = right ? 1 : -1, weight = Math.min(1, p[0] + p[1]);
        float[] back = flip ? new float[] {m.back[0], m.blow[1], m.back[2]} : m.back, blow = flip ? new float[] {m.blow[0], m.back[1], m.blow[2]} : m.blow;
        float look = model.head.xRot * p[1];
        arm(main, back, blow, p, weight, side, look);
        if (m.bothHands) arm(other, new float[] {m.back[0], 35, 0}, new float[] {m.blow[0], 40, 0}, p, weight, side, look);
    }

    private static void arm(ModelPart arm, float[] back, float[] blow, float[] p, float weight, float side, float look) {
        float rad = Mth.DEG_TO_RAD, sum = Math.max(0.001f, p[0] + p[1]);
        arm.xRot = Mth.lerp(weight, arm.xRot, (back[0] * p[0] + blow[0] * p[1]) / sum * rad + look);
        arm.yRot = Mth.lerp(weight, arm.yRot, side * (back[1] * p[0] + blow[1] * p[1]) / sum * rad);
        arm.zRot = Mth.lerp(weight, arm.zRot, side * (back[2] * p[0] + blow[2] * p[1]) / sum * rad);
    }

    /** First person: moves the hand from where vanilla would draw it. */
    static void hand(Player player, PoseStack pose) {
        Family family = Melee.family(player.getMainHandItem());
        float[] p = phase(player, family);
        if (p == null) return;
        Moves m = MOVES.get(family);
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float[] v = new float[6];
        for (int i = 0; i < 6; i++) v[i] = m.handBack[i] * p[0] + m.handBlow[i] * p[1];
        if (mirrored(player, family)) {
            // from the other side: starts across the body and ends where the hand rests
            float[] from = {-.7f, .05f, -.15f, -20, 30, 50}, to = {.15f, 0, -.35f, -50, -35, -30};
            for (int i = 0; i < 6; i++) v[i] = from[i] * p[0] + to[i] * p[1];
        }
        pose.translate(side * v[0], v[1], v[2]);
        pose.translate(side * 0.56f, -0.52f, -0.72f);
        pose.mulPose(Axis.YP.rotationDegrees(side * v[4]));
        pose.mulPose(Axis.ZP.rotationDegrees(side * v[5]));
        pose.mulPose(Axis.XP.rotationDegrees(v[3]));
        pose.translate(-side * 0.56f, 0.52f, 0.72f);
    }
}
