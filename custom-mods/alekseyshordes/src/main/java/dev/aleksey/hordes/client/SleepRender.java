package dev.aleksey.hordes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.sleep.SleepPayload;
import dev.aleksey.hordes.sleep.SleepPose;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Poses den sleepers (lying, slumped, hunched, swaying) and plays their get-up animation,
 * by transforming the whole body before the normal renderer runs. Works for any mob model.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class SleepRender {
    private record Info(int state, SleepPose pose, int ticks, long start) {}

    private static final Map<Integer, Info> INFO = new HashMap<>();
    private static final Set<Integer> PUSHED = new HashSet<>();

    private static final String OWN = AlekseysHordes.MODID;

    private SleepRender() {}

    /**
     * Client-side sleep pose of a den mob (server persistent data is not sent to clients), or null when it
     * is awake. For mobs that animate their own sleep (Blighted roster).
     */
    public static SleepPose pose(int entityId) {
        Info i = INFO.get(entityId);
        return i == null ? null : i.pose;
    }

    /** 0 = fully asleep, rising to 1 as it gets up; 1 when awake (no entry). */
    public static float wakeProgress(int entityId, float partialTick) {
        Info i = INFO.get(entityId);
        if (i == null) return 1f;
        if (i.state != SleepPayload.WAKING) return 0f;
        var level = Minecraft.getInstance().level;
        if (level == null) return 0f;
        return Mth.clamp((level.getGameTime() + partialTick - i.start) / i.ticks, 0f, 1f);
    }

    public static void update(SleepPayload p) {
        if (p.state() == SleepPayload.AWAKE) {
            INFO.remove(p.entityId());
            return;
        }
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0 : level.getGameTime();
        INFO.put(p.entityId(), new Info(p.state(), SleepPose.byId(p.pose()), Math.max(1, p.ticks()), now));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        INFO.clear();
        PUSHED.clear();
    }

    @SubscribeEvent
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        Info info = INFO.get(e.getId());
        if (info == null) {
            // vanilla zombies only: our own (Blighted) mobs carry their own GeckoLib attack animations
            if (e instanceof Zombie z && "minecraft".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(z.getType()).getNamespace())) {
                attackPose(event, z);
            }
            return;
        }
        if (e.isRemoved()) {
            INFO.remove(e.getId());
            return;
        }
        // our own GeckoLib mobs (Blighted) animate their sleep poses themselves via pose()/wakeProgress()
        if (OWN.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace())) return;
        float pt = event.getPartialTick();
        float time = e.level().getGameTime() + pt;
        float f = 1f;   // 1 = fully in the pose, 0 = standing normally
        float jitter = 0f;
        if (info.state == SleepPayload.WAKING) {
            float t = Mth.clamp((time - info.start) / info.ticks, 0f, 1f);
            if (t >= 1f) {
                INFO.remove(e.getId());
                return;
            }
            // first third: twitching in place; then getting up (ease out)
            float rise = t < 0.33f ? 0f : (t - 0.33f) / 0.67f;
            f = 1f - (1f - (1f - rise) * (1f - rise));
            jitter = Mth.sin(time * 2.1f) * 7f * (1f - t);
        }
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        PUSHED.add(e.getId());
        float yaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));          // into the mob's own frame: facing +Z
        float sway = Mth.sin(time * 0.05f + e.getId()) * 3f;
        boolean spider = e instanceof Spider;
        // Zombies (and husks, drowned, villagers) sleep standing up, head down: a forward bow at the waist.
        if (e instanceof Zombie && !info.pose.lying()) {
            ps.mulPose(Axis.XP.rotationDegrees(38f * f + jitter * 0.3f));
            ps.mulPose(Axis.ZP.rotationDegrees(sway * 0.5f * f));
        } else switch (info.pose) {
            case LYING_BACK -> {
                if (spider) {
                    ps.translate(0, e.getBbHeight() * f, 0);
                    ps.mulPose(Axis.ZP.rotationDegrees(180f * f + jitter));
                } else {
                    ps.translate(0, 0.25f * f, 0);
                    ps.mulPose(Axis.XP.rotationDegrees(-90f * f + jitter));
                }
            }
            case LYING_FACE -> {
                ps.translate(0, 0.25f * f, 0);
                ps.mulPose(Axis.XP.rotationDegrees(90f * f + jitter));
            }
            case LYING_SIDE -> {
                ps.translate(0, 0.25f * f, 0);
                ps.mulPose(Axis.ZP.rotationDegrees(88f * f + jitter));
            }
            case SLUMPED_WALL -> {
                ps.translate(0, -0.3f * f, -0.15f * f);
                ps.mulPose(Axis.XP.rotationDegrees(-18f * f + jitter));
                ps.mulPose(Axis.ZP.rotationDegrees(9f * f));
            }
            case HUNCHED -> {
                ps.translate(0, -0.12f * f, 0);
                ps.mulPose(Axis.XP.rotationDegrees(32f * f + jitter));
                ps.mulPose(Axis.ZP.rotationDegrees(sway * f));
            }
            case STANDING -> {
                ps.mulPose(Axis.XP.rotationDegrees(10f * f + jitter * 0.5f));
                ps.mulPose(Axis.ZP.rotationDegrees(sway * 1.3f * f));
            }
        }
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    /**
     * Awake zombies: a forward hunch while they are aggressive, and a lunge into each swing
     * (lean in, step forward, dip), so a hit reads as a hit.
     */
    private static void attackPose(RenderLivingEvent.Pre<?, ?> event, Zombie z) {
        float pt = event.getPartialTick();
        float swing = z.getAttackAnim(pt);
        boolean aggressive = z.isAggressive();
        if (swing <= 0f && !aggressive) return;
        float lunge = Mth.sin(swing * Mth.PI);          // 0 -> 1 -> 0 over the swing
        float hunch = aggressive ? 8f : 0f;
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        PUSHED.add(z.getId());
        float yaw = Mth.rotLerp(pt, z.yBodyRotO, z.yBodyRot);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.translate(0, -0.06f * lunge, 0.28f * lunge);
        ps.mulPose(Axis.XP.rotationDegrees(hunch + 22f * lunge));
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(swing * Mth.TWO_PI) * 6f));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    @SubscribeEvent
    public static void post(RenderLivingEvent.Post<?, ?> event) {
        if (PUSHED.remove(event.getEntity().getId())) event.getPoseStack().popPose();
    }
}
