package dev.aleksey.hordes.infection;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Zombie infection: a hit from a Blighted zombie has a small chance to infect a survival player (chance and time are in
 * WorldConfig, [infection]). Herbal antibiotics cure it in the first half, antibiotics, an antiviral injector or a golden
 * apple at any time. If it runs out uncured the player dies and rises as a Revenant.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Infection {
    public static final String TURNED = "ah_infected_death";
    private static final String IMMUNE_UNTIL = "ah_infection_immune";

    private Infection() {}

    private static int duration() { return WorldConfig.INFECTION_MINUTES.get() * 1200; }

    public static boolean infected(ServerPlayer p) { return p.hasEffect(ModEntities.INFECTION); }

    /** Infected, but still in the first half of the time: herbal antibiotics work. */
    public static boolean early(ServerPlayer p) {
        MobEffectInstance e = p.getEffect(ModEntities.INFECTION);
        return e != null && e.getDuration() >= duration() / 2;
    }

    public static void cure(ServerPlayer p) {
        if (!p.removeEffect(ModEntities.INFECTION)) return;
        p.sendSystemMessage(Component.literal("The infection is gone.").withStyle(ChatFormatting.GREEN));
    }

    public static boolean immune(ServerPlayer p) {
        return p.getPersistentData().getLong(IMMUNE_UNTIL) > p.serverLevel().getServer().overworld().getGameTime();
    }

    public static void immunize(ServerPlayer p, int ticks) {
        p.getPersistentData().putLong(IMMUNE_UNTIL, p.serverLevel().getServer().overworld().getGameTime() + ticks);
    }

    /** Counts down in chat so nobody turns without having been told what to take. */
    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        MobEffectInstance e = p.getEffect(ModEntities.INFECTION);
        if (e == null) return;
        int left = e.getDuration();
        if (left == duration() / 2 - 1) {
            warn(p, "The infection has set in. Herbal antibiotics won't help any more: take antibiotics or a golden apple.");
        } else if (left == 2400 || left == 1200) {
            warn(p, "You will turn in " + left / 1200 + (left == 1200 ? " minute." : " minutes.") + " Take antibiotics or a golden apple now!");
        }
    }

    private static void warn(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.DARK_GREEN));
    }

    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        if (!(event.getSource().getEntity() instanceof BlightedZombie z)) return;
        if (p.serverLevel().getServer().overworld().getDayTime() / 24000L + 1 < WorldConfig.INFECTION_FROM_DAY.get()) return;
        if (infected(p) || immune(p) || p.getRandom().nextDouble() * 100.0 >= WorldConfig.INFECTION_CHANCE.get()) return;
        p.addEffect(new MobEffectInstance(ModEntities.INFECTION, duration(), 0));
        warn(p, "You feel the infection spreading. Take herbal antibiotics soon, or antibiotics or a golden apple later.");
    }

    @SubscribeEvent
    public static void onUse(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !infected(p)) return;
        var stack = event.getItem();
        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) cure(p); // antibiotics: med.TimedMedicine
    }

    @SubscribeEvent
    public static void onExpired(MobEffectEvent.Expired event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getEffectInstance() == null
                || !event.getEffectInstance().is(ModEntities.INFECTION)) return;
        p.getPersistentData().putBoolean(TURNED, true);
        p.hurt(p.damageSources().magic(), 10000f);
        p.getPersistentData().remove(TURNED);
    }
}
