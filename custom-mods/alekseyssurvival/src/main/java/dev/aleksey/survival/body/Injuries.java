package dev.aleksey.survival.body;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.gear.Protection;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The heavy injuries: broken arms, concussions, acid burns, and the pain they cause. What starts them, and their clock.
 * What you feel of them is in client.Daze, client.BodyHud and client.ClientEvents. Numbers: SurvivalConfig [heavyInjuries].
 */
public final class Injuries {
    private Injuries() {}

    /** A hit that got through: a heavy one from a strong enough attacker breaks arms and rattles heads. less = share of the usual chance. */
    static void heavyHit(ServerPlayer p, Body body, BodyPart part, Entity attacker, float damage, double less) {
        boolean heavyHitter = attacker.getType().is(Hits.HEAVY_HITTERS);
        if (!heavyHitter && damage < SurvivalConfig.HEAVY_FROM.get()) return;
        // bosses and golems have no tier: they always count
        boolean zombie = attacker.getType().is(Hits.INFECTS) || attacker.getType().is(Hits.INFECTS_A_LITTLE);
        if ((zombie || !heavyHitter) && SurvivalHooks.get().attackerTier(attacker) < SurvivalConfig.HEAVY_FROM_TIER.get()) return;
        double roll = p.getRandom().nextDouble();
        if (part.arm() && roll < SurvivalConfig.ARM_BREAK.get() * less) breakArm(p, body, part, attacker.getDisplayName());
        if (part == BodyPart.HEAD && roll < SurvivalConfig.CONCUSSION_CHANCE.get() * less) concuss(p, body, attacker.getDisplayName());
    }

    /** A blast close enough to hurt this much; a helmet can save you. */
    static void blast(ServerPlayer p, Body body, float damage) {
        if (damage < SurvivalConfig.CONCUSSION_BLAST.get()) return;
        if (p.getRandom().nextDouble() >= Hits.through(p.getItemBySlot(EquipmentSlot.HEAD), null) * Protection.wounds(p, BodyPart.HEAD, null)) return;
        concuss(p, body, Component.translatable("message.alekseyssurvival.by_blast"));
    }

    static void breakArm(ServerPlayer p, Body body, BodyPart arm, Component by) {
        if (body.part(arm).broken() || body.lost(arm)) return;
        body.breakBone(arm);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SKELETON_HURT, p.getSoundSource(), 1f, 0.6f);
        say(p, Component.translatable("message.alekseyssurvival.broken_arm", by, arm.title()), ChatFormatting.RED);
    }

    public static void concuss(ServerPlayer p, Body body, Component by) {
        int ticks = SurvivalConfig.CONCUSSION_SECONDS.get() * 20;
        if (ticks == 0) return;
        body.concussion = Math.max(body.concussion, body.painkiller > 0 ? ticks / 2 : ticks);
        say(p, Component.translatable("message.alekseyssurvival.concussion", by), ChatFormatting.RED);
    }

    /** Acid lands on whatever was just hit. What covers the part is eaten first, and the skin under it burns half as long. */
    public static void acid(ServerPlayer p, @Nullable Entity by) {
        Body body = Body.of(p);
        if (!Body.tracks(p) || !p.isAlive() || body.down()) return;
        BodyPart part = body.lastHit != null && body.sinceHit <= 1 ? body.lastHit : BodyPart.values()[p.getRandom().nextInt(BodyPart.values().length)];
        acid(p, body, part, by == null ? Component.translatable("message.alekseyssurvival.by_acid") : by.getDisplayName());
    }

    public static void acid(ServerPlayer p, Body body, BodyPart part, Component by) {
        boolean covered = Protection.wounds(p, part, null) < 1;
        for (int i = 0; covered && i < SurvivalConfig.ACID_CLOTHES.get(); i++) Protection.wear(p, part);
        ItemStack armor = p.getItemBySlot(part.cover);
        if (armor.isDamageableItem()) {
            covered = true;
            armor.hurtAndBreak(Math.max(1, (int) (armor.getMaxDamage() * SurvivalConfig.ACID_ARMOR.get())), p, part.cover);
        }
        int ticks = SurvivalConfig.ACID_SECONDS.get() * 20;
        if (ticks == 0 || body.lost(part)) return;
        Body.State s = body.part(part);
        body.sinceHit = 0; // no hearts come back meanwhile
        s.acid = Math.max(s.acid, covered ? ticks / 2 : ticks);
        s.burn = Math.max(1, SurvivalConfig.BURN_MINUTES.get() * 1200);
        say(p, Component.translatable("message.alekseyssurvival.acid", by, part.title()), ChatFormatting.GREEN);
    }

    /** Every tick. */
    static void tick(ServerPlayer p, Body body) {
        if (body.concussion > 0) body.concussion--;
        boolean eats = false, second = p.tickCount % 20 == 0;
        for (BodyPart part : BodyPart.values()) {
            Body.State s = body.part(part);
            if (s.burn > 0) s.burn--;
            if (s.lost()) s.acid = s.burn = 0;
            if (s.acid <= 0) continue;
            if (p.isInWater()) { // water washes it off, the burn stays
                s.acid = 0;
                continue;
            }
            s.acid--;
            eats = true;
            if (second) body.drain(part, SurvivalConfig.ACID_PART.get().floatValue());
        }
        if (eats && p.tickCount % 5 == 0) p.serverLevel().sendParticles(ParticleTypes.ITEM_SLIME, p.getX(), p.getY() + 1, p.getZ(), 2, 0.2, 0.4, 0.2, 0);
        if (!second) return;
        if (eats) {
            body.sinceHit = 0;
            p.setHealth(Math.max(Math.min(p.getHealth(), 1f), p.getHealth() - SurvivalConfig.ACID_HEARTS.get().floatValue()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, p.getSoundSource(), 0.3f, 1.6f);
        }
        body.pain = Math.max(body.painNow(), body.pain - SurvivalConfig.PAIN_EBB.get().floatValue());
    }

    private static void say(ServerPlayer p, Component text, ChatFormatting color) { p.displayClientMessage(text.copy().withStyle(color), true); }
}
