package dev.aleksey.hordes.infection;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Zombie infection: a hit from a Blighted zombie has a small chance to infect a survival player for 10 minutes.
 * Golden apple or Triage antibiotics cure it. If it runs out uncured the player dies and rises as a Revenant.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Infection {
    public static final String TURNED = "ah_infected_death";
    private static final int CHANCE_PERCENT = 4;
    private static final int DURATION = 12000;
    private static final ResourceLocation ANTIBIOTICS = ResourceLocation.fromNamespaceAndPath("triage", "antibiotics");

    private Infection() {}

    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        if (!(event.getSource().getEntity() instanceof BlightedZombie z)) return;
        if (p.getRandom().nextInt(100) >= CHANCE_PERCENT || p.hasEffect(ModEntities.INFECTION)) return;
        p.addEffect(new MobEffectInstance(ModEntities.INFECTION, DURATION, 0));
        p.sendSystemMessage(Component.literal("You feel the infection spreading. Eat a golden apple or take antibiotics!")
                .withStyle(ChatFormatting.DARK_GREEN));
    }

    @SubscribeEvent
    public static void onUse(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasEffect(ModEntities.INFECTION)) return;
        var stack = event.getItem();
        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)
                || BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ANTIBIOTICS)) {
            p.removeEffect(ModEntities.INFECTION);
            p.sendSystemMessage(Component.literal("The infection is gone.").withStyle(ChatFormatting.GREEN));
        }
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
