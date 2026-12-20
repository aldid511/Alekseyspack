package dev.aleksey.hordes.stress;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.hud.StressPayload;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Stress meter, 0-100 (STALKER-like). Rises when hurt (more from zombies), in the dark and while a horde night
 * is on; falls slowly in daylight/light, a lot on waking from sleep and with vodka and cigarettes.
 * Debuffs: 60+ the camera sways a little (client), 85+ weakness. Draft numbers. Stored in the player's persistent data.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Stress {
    private static final String KEY = "ah_stress";

    private Stress() {}

    public static float get(Player p) { return p.getPersistentData().getFloat(KEY); }

    public static void set(ServerPlayer p, float v) {
        float old = get(p);
        float nv = Math.max(0f, Math.min(100f, v));
        p.getPersistentData().putFloat(KEY, nv);
        if (Math.round(old) != Math.round(nv)) PacketDistributor.sendToPlayer(p, new StressPayload(Math.round(nv)));
    }

    public static void add(ServerPlayer p, float d) { set(p, get(p) + d); }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!dev.aleksey.hordes.WorldConfig.STRESS_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.isCreative() || p.isSpectator()) return;
        float d;
        int light = p.level().getMaxLocalRawBrightness(p.blockPosition());
        if (light <= 4) d = 0.3f;                     // dark: creeping dread
        else if (light >= 12) d = -0.25f;             // bright: slowly calms
        else d = -0.05f;
        if (dev.aleksey.hordes.hud.HudState.hordeServerActive()) d += 0.6f; // blood moon night
        add(p, d);
        float s = get(p);
        if (s >= 85f) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!dev.aleksey.hordes.WorldConfig.STRESS_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        add(p, event.getSource().getEntity() instanceof BlightedZombie ? 5f : 2f);
    }

    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent event) {
        if (!dev.aleksey.hordes.WorldConfig.STRESS_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        add(p, -40f);
        p.sendSystemMessage(Component.literal("You slept well. Stress eased.").withStyle(ChatFormatting.GRAY));
    }
}
