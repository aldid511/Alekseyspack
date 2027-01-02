package dev.aleksey.survival.body;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.bars.Habit;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.bars.PassOut;
import dev.aleksey.survival.bars.Stress;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The body's clock: hearts coming back, bleeding, limping, parts healing. Runs the other clocks too, in a fixed order. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Hearts {
    private static final ResourceLocation LIMP = AlekseysSurvival.id("limp"), SWING = AlekseysSurvival.id("bad_arm"), MINING = AlekseysSurvival.id("bad_arm_mining"),
            WEAK = AlekseysSurvival.id("stress_weak"), WEAK_ARM = AlekseysSurvival.id("bad_arm_weak"), STILL = AlekseysSurvival.id("cannot_move");

    private Hearts() {}

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        Body body = Body.of(p);
        if (Body.tracks(p)) {
            tick(p, body);
        } else {
            if (p.hasEffect(AlekseysSurvival.SAFE_LIGHT)) p.removeEffect(AlekseysSurvival.SAFE_LIGHT);
            if (body.down() || body.passingOut > 0) { // switched to creative on the ground
                body.passingOut = 0;
                Down.standUp(p, body, p.getHealth());
            }
        }
        modifiers(p, body);
        if (p.tickCount % 5 == 0) BodyPayload.send(p, body);
    }

    private static void tick(ServerPlayer p, Body body) {
        body.sinceHit++;
        body.sinceFight++;
        if (body.painkiller > 0) body.painkiller--;
        if (body.soloWait > 0) body.soloWait--;
        body.waits.replaceAll((k, left) -> left - 1);
        body.waits.values().removeIf(left -> left <= 0);
        if (PassOut.tick(p, body) || Down.tick(p, body)) return;
        if (p.tickCount % 20 == 0) {
            bleed(p, body);
            if (!p.isAlive() || body.down()) return;
            body.mendSlowly(SurvivalConfig.PART_REGEN.get().floatValue() / 60f);
            float back = regen(p, body);
            if (back > 0f && p.getHealth() < p.getMaxHealth()) {
                p.heal(back);
                p.causeFoodExhaustion(back * SurvivalConfig.REGEN_FOOD.get().floatValue());
            }
            float limit = limit(p, body);
            if (p.getHealth() > limit) p.setHealth(limit);
        }
        if (p.tickCount % 60 == 0 && p.isSprinting() && body.limping() && body.painkiller == 0) {
            float cost = SurvivalConfig.LIMP_COST.get().floatValue();
            if (p.getHealth() - cost >= SurvivalConfig.LIMP_FLOOR.get()) p.setHealth(p.getHealth() - cost);
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT, p.getSoundSource(), 0.5f, 0.8f);
            p.displayClientMessage(Component.translatable("message.alekseyssurvival.leg_sprint").withStyle(ChatFormatting.RED), true);
        }
        Injuries.tick(p, body);
        Stress.tick(p, body);
        Habit.tick(p, body);
        Infection.tick(p, body);
    }

    private static void bleed(ServerPlayer p, Body body) {
        int closes = SurvivalConfig.LIGHT_CLOSES.get() * 20;
        for (BodyPart part : BodyPart.values()) {
            Body.State s = body.part(part);
            if (s.bleed == Body.HEAVY) body.drain(part, SurvivalConfig.HEAVY_PART_DRAIN.get().floatValue());
            if (s.bleed == Body.LIGHT && closes > 0 && (s.bleedTicks += 20) >= closes) s.bleed = Body.NONE;
        }
        if (body.worstBleed() < Body.HEAVY) return;
        float left = p.getHealth() - SurvivalConfig.HEAVY_DRAIN.get().floatValue();
        if (left > 0f) p.setHealth(left);
        else Down.collapse(p, body);
    }

    /** HP that come back this second. */
    static float regen(ServerPlayer p, Body body) {
        if (!p.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION) || body.sinceHit < SurvivalConfig.CALM_SECONDS.get() * 20
                || body.bleeding() || body.lost(BodyPart.CHEST) || body.stress >= Stress.PUNISHED) return 0f;
        int food = p.getFoodData().getFoodLevel();
        if (food == 0) return 0f;
        double per = SurvivalConfig.HEART_REGEN.get();
        if (food >= 14) per *= SurvivalConfig.WELL_FED.get();
        else if (food <= 6) per *= SurvivalConfig.HUNGRY.get();
        if (body.stress >= Stress.TIRED) per *= SurvivalConfig.STRESS_REGEN.get();
        if (p.hasEffect(AlekseysSurvival.NICOTINE_SICK)) per *= 0.5;
        per *= 1 - body.trouble(BodyPart.CHEST);
        return (float) per;
    }

    /** HP you can have now: infection and stress keep some hearts empty. */
    public static float limit(ServerPlayer p, Body body) {
        return Math.max(2f, p.getMaxHealth() - 2f * (Infection.heartsLost(body) + Stress.heartsLost(body)));
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Body.tracks(p)) return;
        float room = limit(p, Body.of(p)) - p.getHealth();
        if (event.getAmount() > room) event.setAmount(Math.max(0f, room));
        if (event.getAmount() <= 0f) event.setCanceled(true);
    }

    private static void modifiers(ServerPlayer p, Body body) {
        boolean on = Body.tracks(p);
        double pain = body.painkiller > 0 ? SurvivalConfig.PAIN_LEFT.get() : 1, legs = pain * body.legs(), arms = pain * body.arms();
        set(p, Attributes.MOVEMENT_SPEED, LIMP, -SurvivalConfig.LIMP.get() * legs, on && legs > 0);
        set(p, Attributes.ATTACK_SPEED, SWING, -SurvivalConfig.ARM_SWING.get() * arms, on && arms > 0);
        set(p, Attributes.ATTACK_DAMAGE, WEAK_ARM, -SurvivalConfig.ARM_WEAK.get() * arms, on && arms > 0);
        set(p, Attributes.BLOCK_BREAK_SPEED, MINING, -SurvivalConfig.ARM_MINING.get() * arms, on && arms > 0);
        set(p, Attributes.ATTACK_DAMAGE, WEAK, -SurvivalConfig.STRESS_WEAK.get(), on && body.stress >= Stress.PUNISHED);
        boolean still = on && body.passingOut > 0;
        set(p, Attributes.MOVEMENT_SPEED, STILL, -1, still);
        set(p, Attributes.JUMP_STRENGTH, STILL, -1, still || on && body.down());
    }

    private static void set(ServerPlayer p, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean on) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null) return;
        AttributeModifier now = a.getModifier(id);
        if (!on) {
            if (now != null) a.removeModifier(id);
        } else if (now == null || now.amount() != amount) {
            a.addOrUpdateTransientModifier(new AttributeModifier(id, amount, Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** A full night's sleep: parts heal a good bit, and half the stress bar is gone. */
    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Body.tracks(p) || !p.isSleepingLongEnough()) return;
        Body body = Body.of(p);
        double back = SurvivalConfig.SLEEP_RESTORES.get();
        if (back > 0) body.restore(BodyPart.values().length, (float) back);
        body.healEach(SurvivalConfig.SLEEP_HEAL.get().floatValue());
        Stress.add(p, -SurvivalConfig.CALM_SLEEP.get().floatValue());
    }
}
