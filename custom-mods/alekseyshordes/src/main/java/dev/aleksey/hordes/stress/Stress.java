package dev.aleksey.hordes.stress;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.hud.HudState;
import dev.aleksey.hordes.hud.StressPayload;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Stress meter, 0-100 (STALKER-like). It builds slowly, and only after a while (onsetSeconds) in the dark, near
 * zombies or in a horde night; hits add a little at once. Light, a campfire, good meals, sleep, poppy tea, vodka and
 * cigarettes bring it down. High stress sways the camera a little (client) and, right at the top, weakens you.
 * Every number is in WorldConfig, [stress_meter]. Stored in the player's persistent data, so it resets on death.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Stress {
    private static final String KEY = "ah_stress";
    /** Seconds in a row spent somewhere stressful. */
    private static final String EXPOSED = "ah_stress_exposed";
    private static final float SLEEP_RELIEF = 50f, MEAL_RELIEF = 6f;
    /** Nutrition from which food counts as a proper meal (cooked meat, stews). */
    private static final int MEAL_NUTRITION = 6;

    private Stress() {}

    private static boolean active(Player p) {
        return WorldConfig.STRESS_ENABLED.get() && !p.isCreative() && !p.isSpectator();
    }

    public static float get(Player p) { return p.getPersistentData().getFloat(KEY); }

    public static void set(ServerPlayer p, float v) {
        float old = get(p);
        float nv = Math.max(0f, Math.min(100f, v));
        p.getPersistentData().putFloat(KEY, nv);
        if (Math.round(old) != Math.round(nv)) send(p);
    }

    public static void add(ServerPlayer p, float d) { set(p, get(p) + d); }

    private static void send(ServerPlayer p) { PacketDistributor.sendToPlayer(p, new StressPayload(Math.round(get(p)))); }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !active(p)) return;
        int light = p.level().getMaxLocalRawBrightness(p.blockPosition());
        double gain = 0;
        if (light <= 4) gain += WorldConfig.STRESS_DARK.get() * (p.getY() < 0 ? 1.5 : 1.0);
        if (HudState.hordeServerActive()) gain += WorldConfig.STRESS_HORDE_NIGHT.get();
        if (!p.level().getEntitiesOfClass(BlightedZombie.class, p.getBoundingBox().inflate(10)).isEmpty()) {
            gain += WorldConfig.STRESS_NEAR_ZOMBIES.get();
        }
        int exposed = gain > 0 ? p.getPersistentData().getInt(EXPOSED) + 1 : 0;
        p.getPersistentData().putInt(EXPOSED, exposed);
        if (gain > 0) {
            if (exposed > WorldConfig.STRESS_ONSET_SECONDS.get()) add(p, (float) gain);
        } else if (get(p) > 0f) {
            double calm = WorldConfig.STRESS_CALM.get();
            add(p, (float) -(byCampfire(p) ? calm * 2 : light >= 12 ? calm : calm * 0.2));
        }
        if (get(p) >= WorldConfig.STRESS_WEAKNESS_FROM.get()) {
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
        }
    }

    private static boolean byCampfire(ServerPlayer p) {
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-4, -2, -4), p.blockPosition().offset(4, 2, 4))) {
            if (CampfireBlock.isLitCampfire(p.level().getBlockState(pos))) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !active(p)) return;
        boolean zombie = event.getSource().getEntity() instanceof BlightedZombie;
        add(p, (zombie ? WorldConfig.STRESS_ZOMBIE_HIT : WorldConfig.STRESS_HIT).get().floatValue());
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !active(p)) return;
        FoodProperties food = event.getItem().get(DataComponents.FOOD);
        if (food != null && food.nutrition() >= MEAL_NUTRITION) add(p, -MEAL_RELIEF);
    }

    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !active(p) || !p.isSleepingLongEnough() || get(p) < 1f) return;
        add(p, -SLEEP_RELIEF);
        p.sendSystemMessage(Component.literal("You slept well. Stress eased.").withStyle(ChatFormatting.GRAY));
    }

    // The client keeps its own copy for the bar, so refresh it whenever the player entity is new.
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) send(p); }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) send(p); }
}
