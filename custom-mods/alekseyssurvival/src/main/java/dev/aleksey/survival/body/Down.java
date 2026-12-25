package dev.aleksey.survival.body;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.med.Med;
import dev.aleksey.survival.med.MedItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Knocked down: at 0 hearts you crawl for a while instead of dying. A friend holding right-click or a combat stim gets
 * you up; alone you get up if nothing is near when the time ends. Otherwise you die and rise ({@link #RISES}).
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Down {
    /** Persistent-data flag on a player whose body gets up again after this death (read by the horde mod's Revenant). */
    public static final String RISES = "as_rises";
    public static final ResourceKey<DamageType> BLED_OUT = damage("bled_out"), TURNED = damage("turned");
    private static final int SAFE_TICKS = 20;

    private Down() {}

    private static ResourceKey<DamageType> damage(String id) { return ResourceKey.create(Registries.DAMAGE_TYPE, AlekseysSurvival.id(id)); }

    /** Dies now, for good, and rises. */
    public static void die(ServerPlayer p, ResourceKey<DamageType> how) {
        p.getPersistentData().putBoolean(RISES, true);
        p.hurt(p.damageSources().source(how), Float.MAX_VALUE);
        if (p.isAlive()) p.getPersistentData().remove(RISES); // something refused the death
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Body.tracks(p)) return;
        Body body = Body.of(p);
        DamageSource source = event.getSource();
        if (body.down()) {
            p.getPersistentData().putBoolean(RISES, true);
            p.setForcedPose(null);
            return;
        }
        if (!SurvivalConfig.DOWN_ENABLED.get() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        knockDown(p, body);
    }

    public static void knockDown(ServerPlayer p, Body body) {
        body.down = SurvivalConfig.DOWN_SECONDS.get() * 20;
        body.revive = 0;
        p.stopRiding();
        p.stopUsingItem();
        p.clearFire();
        p.setHealth(Math.min(SurvivalConfig.DOWN_HP.get().floatValue(), p.getMaxHealth()));
        p.setForcedPose(Pose.SWIMMING);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BIG_FALL, p.getSoundSource(), 1f, 0.8f);
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("message.alekseyssurvival.down", p.getDisplayName()), false);
    }

    /** The hearts ran out without a hit. */
    static void collapse(ServerPlayer p, Body body) {
        if (SurvivalConfig.DOWN_ENABLED.get()) knockDown(p, body);
        else die(p, BLED_OUT);
    }

    /** Returns true while the player is on the ground. */
    static boolean tick(ServerPlayer p, Body body) {
        if (!body.down()) return false;
        if (p.getForcedPose() != Pose.SWIMMING) p.setForcedPose(Pose.SWIMMING); // after a relog
        if (body.revive > 0 && p.tickCount % 2 == 0) body.revive--; // helping has to go on; onHelp adds faster than this
        if (--body.down > 0) return true;
        double near = SurvivalConfig.SOLO_CLEAR.get();
        boolean clear = p.level().getEntities(p, p.getBoundingBox().inflate(near), e -> e instanceof Enemy && e.isAlive()).isEmpty();
        if (clear && body.soloWait == 0) {
            standUp(p, body, SurvivalConfig.UP_HP.get().floatValue());
            body.soloWait = SurvivalConfig.SOLO_COOLDOWN.get() * 1200;
            p.displayClientMessage(Component.translatable("message.alekseyssurvival.up_alone"), true);
        } else {
            body.down = 1; // still down while dying, so the death counts as one
            die(p, BLED_OUT);
        }
        return true;
    }

    public static void standUp(ServerPlayer p, Body body, float health) {
        body.down = 0;
        body.revive = 0;
        body.sinceHit = 0;
        p.setForcedPose(null);
        p.setHealth(Math.min(health, Hearts.limit(p, body)));
    }

    /** A moment of grace, so the hit that put you down doesn't also finish you. */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Body body = Body.of(p);
        boolean justDown = body.down() && body.down > SurvivalConfig.DOWN_SECONDS.get() * 20 - SAFE_TICKS;
        if (justDown || body.passingOut > Body.PassOutTimes.UP) event.setCanceled(true);
    }

    /** Held right-click arrives every 4 ticks; a combat stim works at once. */
    @SubscribeEvent
    public static void onHelp(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (!(target instanceof ServerPlayer friend) || !(event.getEntity() instanceof ServerPlayer helper)) return;
        Body body = Body.of(friend);
        if (!body.down() || Body.of(helper).down()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getItemStack().getItem() instanceof MedItem m && m.med == Med.COMBAT_STIM) {
            m.med.apply(friend);
            if (!helper.isCreative()) event.getItemStack().shrink(1);
            return;
        }
        body.revive += 6; // 4 for the time passed, 2 for what tick() took off
        if (body.revive >= SurvivalConfig.REVIVE_SECONDS.get() * 20) standUp(friend, body, SurvivalConfig.UP_HP.get().floatValue());
        else helper.displayClientMessage(Component.translatable("message.alekseyssurvival.helping", friend.getDisplayName(),
                100 * body.revive / (SurvivalConfig.REVIVE_SECONDS.get() * 20)), true);
    }

    /** On the ground nothing but a combat stim can be used. Guns still fire: they don't go through here. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Body.of(p).down()) return;
        if (event.getItemStack().getItem() instanceof MedItem m && m.med == Med.COMBAT_STIM) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }
}
