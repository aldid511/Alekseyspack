package dev.aleksey.survival.bars;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.Hits;
import dev.aleksey.survival.rest.Seat;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * Stress, 0 to 120: how long you have gone without a break. Fills over hours of play, falls while you rest. Past 100
 * it punishes; at the top you pass out ({@link PassOut}). Numbers: SurvivalConfig [stress].
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Stress {
    /** Where the effects start. */
    public static final int WORN = 50, TIRED = 75, PUNISHED = 100, MORTAL = 110;
    public static final int MAX = 120;
    private static final int FIGHT_TICKS = 200;
    /** When staying up starts and stops to count: time to get to bed after dark. */
    private static final int LATE = 14000, DAWN = 23000;
    private static final int[] WARN_AT = {TIRED, PUNISHED, MORTAL};

    private Stress() {}

    public static void add(ServerPlayer p, float points) {
        Body body = Body.of(p);
        float before = body.stress;
        body.stress = Math.max(0f, Math.min(MAX, before + points));
        for (int at : WARN_AT) {
            if (before >= at || body.stress < at) continue;
            p.sendSystemMessage(Component.translatable("message.alekseyssurvival.stress." + at).withStyle(at == TIRED ? ChatFormatting.GOLD : ChatFormatting.RED));
            Component more = at == MORTAL ? SurvivalHooks.get().collapseWarning(p) : null;
            if (more != null) p.sendSystemMessage(more.copy().withStyle(ChatFormatting.DARK_RED));
        }
    }

    /** Hearts that stay empty. */
    public static int heartsLost(Body body) { return body.stress >= MORTAL ? 3 : 0; }

    /** What is taking stress off you, the strongest first. */
    public enum Calm {
        RELAXED, LIGHT, SITTING, RESTING;
        public final String id = name().toLowerCase(java.util.Locale.ROOT);
    }

    private static boolean safeLight(ServerPlayer p) { return SurvivalHooks.get().nearLight(p, SurvivalConfig.LIGHT_RANGE.get()); }

    /** For the player's screen: null while stress stands still or rises. */
    public static @Nullable Calm calming(Player player, Body body) {
        if (!(player instanceof ServerPlayer p) || trend(p, body) >= 0f) return null;
        return p.hasEffect(AlekseysSurvival.RELAXED) ? Calm.RELAXED : safeLight(p) ? Calm.LIGHT : p.getVehicle() instanceof Seat ? Calm.SITTING : Calm.RESTING;
    }

    private static boolean busy(Player p, Body body) { return p.isSprinting() || body.sinceFight < FIGHT_TICKS; }

    public static void tick(ServerPlayer p, Body body) {
        sprint(p, body);
        if (p.tickCount % 20 == 0) {
            if (!safeLight(p)) p.removeEffect(AlekseysSurvival.SAFE_LIGHT);
            else if (!p.hasEffect(AlekseysSurvival.SAFE_LIGHT)) p.addEffect(new MobEffectInstance(AlekseysSurvival.SAFE_LIGHT, MobEffectInstance.INFINITE_DURATION, 0, true, false, true));
        }
        if (!SurvivalConfig.STRESS_ENABLED.get()) {
            body.stress = 0f;
            return;
        }
        if (p.tickCount % 20 == 10) add(p, change(p, body) / 60f);
        if (body.stress >= SurvivalConfig.PASS_OUT_AT.get()) PassOut.start(p, body);
    }

    /** Which way the bar is going: points per minute. */
    public static float trend(Player player, Body body) {
        return player instanceof ServerPlayer p && Body.tracks(p) && SurvivalConfig.STRESS_ENABLED.get() && body.stress > 0 ? change(p, body) : 0f;
    }

    private static float change(ServerPlayer p, Body body) {
        float gain = gain(p, body);
        return gain - calm(p, body, gain);
    }

    private static float gain(ServerPlayer p, Body body) {
        double g = 0;
        if (p.isSprinting()) g += SurvivalConfig.STRESS_SPRINT.get();
        if (body.sinceFight < FIGHT_TICKS) g += SurvivalConfig.STRESS_FIGHT.get();
        if (p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 4 || !p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(10), e -> e.isAlive() && (e.getType().is(Hits.INFECTS) || e.getType().is(Hits.INFECTS_A_LITTLE))).isEmpty()) {
            g += SurvivalConfig.STRESS_DARK.get();
        }
        ServerLevel level = p.serverLevel();
        if (level.dimension() == Level.OVERWORLD && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)
                && !SurvivalHooks.get().noSleepTonight(p)) {
            g += nightGain(level.getDayTime(), body.stress, p.isSleeping());
        }
        return (float) g;
    }

    /** Points a minute for staying up this late. */
    public static float nightGain(long dayTime, float stress, boolean sleeping) {
        long time = dayTime % 24000L;
        if (sleeping || time < LATE || time >= DAWN || stress >= SurvivalConfig.NIGHT_STRESS_CAP.get()) return 0f;
        return SurvivalConfig.STRESS_NIGHT.get().floatValue();
    }

    private static float calm(ServerPlayer p, Body body, float gain) {
        boolean sits = p.getVehicle() instanceof Seat, busy = busy(p, body);
        double c = busy ? 0 : sits ? SurvivalConfig.CALM_SIT.get() : gain == 0f ? SurvivalConfig.CALM_REST.get() : 0;
        if (p.hasEffect(AlekseysSurvival.RELAXED)) {
            c = Math.max(c, SurvivalConfig.CALM_ITEM.get() * (sits || byCampfire(p) ? SurvivalConfig.CALM_BOOST.get() : 1));
        }
        if (!busy && safeLight(p)) c += SurvivalConfig.CALM_LIGHT.get();
        return (float) c;
    }

    private static boolean byCampfire(ServerPlayer p) {
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-4, -2, -4), p.blockPosition().offset(4, 2, 4))) {
            if (CampfireBlock.isLitCampfire(p.level().getBlockState(pos))) return true;
        }
        return false;
    }

    /** From 100, or sick from smoking, a sprint lasts only so long; at the mortal signs there is none. */
    private static void sprint(ServerPlayer p, Body body) {
        if (body.stress < PUNISHED && !p.hasEffect(AlekseysSurvival.NICOTINE_SICK)) body.sprinted = 0;
        else if (body.sprinted < 0) body.sprinted++;
        else if (!p.isSprinting()) body.sprinted = Math.max(0, body.sprinted - 1);
        else if (++body.sprinted >= SurvivalConfig.SPRINT_SECONDS.get() * 20) body.sprinted = -20 * SurvivalConfig.SPRINT_REST.get();
        if (p.isSprinting() && !maySprint(body)) p.setSprinting(false);
    }

    public static boolean maySprint(Body body) { return body.sprinted >= 0 && body.stress < MORTAL; }

    /** Adds to what is left, so a second cigarette is never wasted. */
    public static void relax(ServerPlayer p, int ticks) {
        MobEffectInstance now = p.getEffect(AlekseysSurvival.RELAXED);
        if (now != null) ticks += now.getDuration();
        p.addEffect(new MobEffectInstance(AlekseysSurvival.RELAXED, ticks, 0, true, false, true));
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Body.tracks(p) && SurvivalConfig.STRESS_ENABLED.get()) add(p, SurvivalConfig.STRESS_JUMP.get().floatValue());
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        FoodProperties food = event.getItem().get(DataComponents.FOOD);
        if (food != null && food.nutrition() >= SurvivalConfig.HOT_MEAL.get()) relax(p, SurvivalConfig.HOT_MEAL_SECONDS.get() * 20);
    }
}
