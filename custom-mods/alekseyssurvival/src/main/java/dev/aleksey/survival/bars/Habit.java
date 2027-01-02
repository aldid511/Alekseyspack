package dev.aleksey.survival.bars;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.body.Body;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Smoking and drinking: a few calm you, one too many makes you ill until the body is rid of it. Too much smoke: short of
 * breath (Stress.sprint), a cough, hearts come back at half speed (Hearts). Drunk: your aim drifts (client), the immune
 * system works at half strength (Infection). Later: addiction and withdrawal, on top of {@link Body#doses}.
 */
public enum Habit {
    NICOTINE, ALCOHOL;

    public final String id = name().toLowerCase(Locale.ROOT);

    /** How many are fine at once. */
    public int limit() { return limitSetting().get(); }
    private IntValue limitSetting() { return this == NICOTINE ? SurvivalConfig.NICOTINE_LIMIT : SurvivalConfig.ALCOHOL_LIMIT; }
    private DeferredHolder<MobEffect, MobEffect> illness() { return this == NICOTINE ? AlekseysSurvival.NICOTINE_SICK : AlekseysSurvival.DRUNK; }

    /** One more cigarette or drink. */
    public void take(ServerPlayer p) {
        Body body = Body.of(p);
        if (!Body.tracks(p)) return;
        float over = body.doses.merge(id, 1f, Float::sum) - limit();
        if (over <= 0f) return;
        boolean already = p.hasEffect(illness());
        int ticks = Math.max(1200, (int) (over * SurvivalConfig.DOSE_MINUTES.get() * 1200));
        p.addEffect(new MobEffectInstance(illness(), ticks, 0, false, false, true));
        if (this == ALCOHOL) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
        if (!already) p.sendSystemMessage(Component.translatable("message.alekseyssurvival.too_much." + id).withStyle(ChatFormatting.GOLD));
    }

    public static void tick(ServerPlayer p, Body body) {
        if (p.tickCount % 20 == 15 && !body.doses.isEmpty()) {
            float gone = 1f / (60f * SurvivalConfig.DOSE_MINUTES.get());
            body.doses.replaceAll((k, left) -> left - gone);
            body.doses.values().removeIf(left -> left <= 0f);
        }
        if (p.hasEffect(AlekseysSurvival.NICOTINE_SICK) && p.getRandom().nextInt(400) == 0) { // about every 20 seconds
            p.level().playSound(null, p.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 0.5f, 0.6f);
        }
    }
}
