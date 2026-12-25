package dev.aleksey.survival.bars;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.Body.PassOutTimes;
import dev.aleksey.survival.body.Down;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/** Passing out at the top of the stress bar: a black screen, then you get up in front of the nearest horde. */
public final class PassOut {
    private PassOut() {}

    public static void start(ServerPlayer p, Body body) {
        if (body.passingOut > 0 || body.down()) return;
        if (SurvivalHooks.get().inArena(p)) { // leaving would skip the fight
            body.stress = SurvivalConfig.WAKE_STRESS.get();
            Down.knockDown(p, body);
            return;
        }
        body.passingOut = PassOutTimes.BLACK + PassOutTimes.UP;
        p.stopRiding();
        p.stopUsingItem();
        p.closeContainer();
        p.setForcedPose(Pose.SWIMMING);
    }

    /** Returns true while it is going on. */
    public static boolean tick(ServerPlayer p, Body body) {
        if (body.passingOut == 0) return false;
        if (--body.passingOut == PassOutTimes.UP) wakeUp(p, body);
        if (body.passingOut == 0 && !body.down()) p.setForcedPose(null);
        return body.passingOut > 0;
    }

    private static void wakeUp(ServerPlayer p, Body body) {
        Vec3 at = SurvivalHooks.get().nearestHorde(p, SurvivalConfig.HORDE_WITHIN.get(), SurvivalConfig.HORDE_DISTANCE.get());
        if (at != null) p.teleportTo(p.serverLevel(), at.x, at.y, at.z, p.getRandom().nextFloat() * 360f, 0f);
        p.fallDistance = 0f;
        body.stress = SurvivalConfig.WAKE_STRESS.get();
        body.sinceHit = 0;
        p.setHealth(Math.max(1f, p.getMaxHealth() * SurvivalConfig.WAKE_HEALTH.get().floatValue()));
        SurvivalHooks.get().wakeHorde(p);
        p.sendSystemMessage(Component.translatable("message.alekseyssurvival.woke_up").withStyle(ChatFormatting.RED));
    }
}
