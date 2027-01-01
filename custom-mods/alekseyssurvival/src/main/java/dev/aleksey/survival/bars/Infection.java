package dev.aleksey.survival.bars;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.Down;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Infection, 0 to 100. Hits fill it, medicine and the immune system push it back; stress weakens the immune system.
 * At 100 you have a few minutes before you die and rise. Numbers: SurvivalConfig [infection].
 * Still to come: virus fog and the boss's voice, through {@link #add} (the voice with a cap of 25), and the mask.
 */
public final class Infection {
    public static final int SICK = 25, WEAK = 50, FAILING = 75, FULL = 100;
    private static final int[] WARN_AT = {SICK, WEAK, FAILING};

    private Infection() {}

    /** Adds points, but never above the cap; a bar that is already higher stays as it is. */
    public static void add(ServerPlayer p, float points, float cap) {
        Body body = Body.of(p);
        if (!SurvivalConfig.INFECTION_ENABLED.get() || body.infection >= cap) return;
        float before = body.infection;
        body.infection = Math.min(cap, before + points);
        for (int at : WARN_AT) {
            if (before < at && body.infection >= at) tell(p, "message.alekseyssurvival.infection." + at);
        }
        if (body.infection >= FULL && body.turning == 0) {
            body.turning = SurvivalConfig.TURN_MINUTES.get() * 1200;
            p.sendSystemMessage(Component.translatable("message.alekseyssurvival.infection.100", SurvivalConfig.TURN_MINUTES.get()).withStyle(ChatFormatting.RED));
        }
    }

    public static void fromHit(ServerPlayer p, float points) {
        if (p.server.overworld().getDayTime() / 24000L + 1 >= SurvivalConfig.INFECTION_FROM_DAY.get()) add(p, points, FULL);
    }

    public static void cure(ServerPlayer p, float points) {
        Body body = Body.of(p);
        boolean had = body.infection >= SICK;
        body.infection = Math.max(0f, body.infection - points);
        if (body.infection < FULL) body.turning = 0;
        if (had && body.infection < 1f) p.sendSystemMessage(Component.translatable("message.alekseyssurvival.infection.gone").withStyle(ChatFormatting.GREEN));
    }

    /** Hearts that stay empty. */
    public static int heartsLost(Body body) { return body.infection >= FAILING ? 4 : body.infection >= WEAK ? 2 : 0; }

    /** How much of the immune system stress and drink leave working, 0 to 1. */
    public static float immuneShare(Player p, Body body) {
        float share = body.stress >= Stress.PUNISHED ? 0.25f : body.stress >= Stress.TIRED ? 0.5f : body.stress >= Stress.WORN ? 0.75f : 1f;
        return p.hasEffect(AlekseysSurvival.DRUNK) ? share * 0.5f : share;
    }

    /** Points the immune system takes off per minute. */
    static double immune(ServerPlayer p, Body body) {
        double rate = SurvivalConfig.IMMUNE.get();
        if (SurvivalHooks.get().nearLight(p, SurvivalConfig.LIGHT_RANGE.get())) rate *= SurvivalConfig.IMMUNE_LIGHT.get();
        return rate * immuneShare(p, body);
    }

    public static void tick(ServerPlayer p, Body body) {
        if (!SurvivalConfig.INFECTION_ENABLED.get()) {
            body.infection = body.turning = 0;
            return;
        }
        if (body.turning > 0) { // the immune system has lost: only medicine helps now
            if (body.turning == 2400 || body.turning == 1200) {
                p.sendSystemMessage(Component.translatable("message.alekseyssurvival.turning", body.turning / 1200).withStyle(ChatFormatting.RED));
            }
            if (--body.turning == 0) Down.die(p, Down.TURNED);
            return;
        }
        if (body.infection <= 0f) return;
        if (p.tickCount % 20 == 5) cure(p, (float) immune(p, body) / 60f);
        if (body.infection >= SICK && p.getRandom().nextInt(1100) == 0) { // about once a minute; a stand-in for a real cough
            p.level().playSound(null, p.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 0.5f, 0.6f);
        }
    }

    private static void tell(ServerPlayer p, String key) { p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.DARK_GREEN)); }
}
