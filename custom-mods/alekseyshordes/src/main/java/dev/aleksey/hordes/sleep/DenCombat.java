package dev.aleksey.hordes.sleep;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Den mobs are high-tier horde mobs: they hit harder by floor band (tags den_tier_low / mid / high, set by the
 * den generator) and their blows get through armour: armour and Protection stop only half as much as usual.
 * Without this a zombie did nothing to a player in full netherite.
 *
 * Bleeds: Triage rolls bleeds per point of damage (triage-server.toml [bleeding] chancePerDamage) and
 * exposes no per-source hook in this repo, so den hits are not yet made less bleed-prone. That needs a hook
 * from Triage's side (the meds thread owns it).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class DenCombat {
    private static final ResourceLocation DAMAGE = AlekseysHordes.id("den_tier_damage");
    public static final float ARMOR_KEPT = 0.5f, ENCHANT_KEPT = 0.5f;

    /** Sleepers of roadside ruins: ordinary zombies that a new player can fight. */
    private static final String RUIN = "den_tier_ruin";

    private DenCombat() {}

    /** Adds the tier's attack bonus once (attribute modifiers are saved with the mob). */
    static void arm(Mob m) {
        var attack = m.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null || attack.hasModifier(DAMAGE)) return;
        // flat, much harder than before (doubled 2.5 / 4 / 6): the den hits hard, the bleed side is Triage's (see note)
        double bonus = m.getTags().contains(RUIN) ? 1.5 : m.getTags().contains("den_tier_high") ? 12 : m.getTags().contains("den_tier_low") ? 5 : 8;
        attack.addPermanentModifier(new AttributeModifier(DAMAGE, bonus, AttributeModifier.Operation.ADD_VALUE));
    }

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        if (!(event.getSource().getEntity() instanceof Mob m) || !m.getTags().contains(Sleepers.TAG_SLEEPER) || m.getTags().contains(RUIN)) return;
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * ARMOR_KEPT);
        event.addReductionModifier(DamageContainer.Reduction.ENCHANTMENTS, (container, reduction) -> reduction * ENCHANT_KEPT);
    }
}
