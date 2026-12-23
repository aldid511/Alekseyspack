package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Zombie attacks use a separate armor-pierce value. Regular armor is almost fully pierced.
 * Each military piece absorbs MIL_PER_PIECE, scaled by how close its H tier is to the attacking mob's tier.
 * Numbers live in {@link GearTuning}.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class GearDamage {
    private GearDamage() {}

    /** Same key HordeDirector stores a horde zombie's week under. */
    private static final String WEEK_KEY = "ah_week";
    /** Endgame power armor (MekaSuit) that stops zombie hits like a military set. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> POWER_ARMOR = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, dev.aleksey.hordes.AlekseysHordes.id("power_armor"));

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Zombie zombie)) return;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        int mobTier = mobTier(zombie);
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, vanillaAbsorb) -> {
            double vanilla = vanillaAbsorb * (1.0 - GearTuning.VANILLA_PIERCE);
            double mil = Math.min(GearTuning.MIL_CAP, militaryAbsorb(target, mobTier)) * (1.0 - GearTuning.MIL_PIERCE);
            return (float) (vanilla + container.getNewDamage() * mil);
        });
    }

    /** H tier of an attacking zombie: its horde week's tier, its own tier (world and cave zombies), or the vanilla default for plain zombies. */
    public static int mobTier(Zombie z) {
        int week = z.getPersistentData().getInt(WEEK_KEY);
        if (week > 0) return NightPlan.tier(week);
        if (z instanceof BlightedZombie b && (b.kind().world() || b.worldTier() > 0)) return b.worldTier();
        return GearTuning.VANILLA_MOB_TIER;
    }

    /** Armor effectiveness for one piece of the given tier against a mob of the given tier. */
    public static double effectiveness(int armorTier, int mobTier) {
        int gap = mobTier - armorTier;
        return gap <= 0 ? 1.0 : Math.max(0.0, 1.0 - gap * GearTuning.TIER_GAP_PENALTY);
    }

    /** Total military absorb (before the pierce share) the entity gets from its worn pieces. */
    public static double militaryAbsorb(LivingEntity e, int mobTier) {
        double sum = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = e.getItemBySlot(slot);
            if (s.getItem() instanceof dev.aleksey.hordes.gear.MilitaryArmorItem m) {
                sum += GearTuning.MIL_PER_PIECE * effectiveness(m.tier(), mobTier);
            } else if (s.is(POWER_ARMOR)) {
                sum += GearTuning.MIL_PER_PIECE * effectiveness(GearTuning.POWER_ARMOR_TIER, mobTier);
            }
        }
        return sum;
    }

    /** Number of military armor pieces the entity wears. */
    public static int militaryPieces(LivingEntity e) {
        int n = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (e.getItemBySlot(slot).getItem() instanceof MilitaryArmorItem) n++;
        }
        return n;
    }
}
