package dev.aleksey.hordes.gear;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.aleksey.hordes.AlekseysHordes;

/**
 * Zombie attacks use a separate armor-pierce value.
 * Regular armor: zombies pierce it almost fully (the vanilla absorb is scaled down to 1 - VANILLA_PIERCE).
 * Military armor: each piece absorbs MIL_PER_PIECE of the hit, capped at MIL_CAP, and zombies only partly
 * pierce it (its absorb is scaled by 1 - MIL_PIERCE).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class GearDamage {
    private GearDamage() {}

    public static final double VANILLA_PIERCE = 0.95;
    public static final double MIL_PIERCE = 0.30;
    public static final double MIL_PER_PIECE = 0.15;
    public static final double MIL_CAP = 0.60;

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Zombie)) return;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        event.addReductionModifier(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR,
                (container, vanillaAbsorb) -> {
                    double vanilla = vanillaAbsorb * (1.0 - VANILLA_PIERCE);
                    double mil = Math.min(MIL_CAP, militaryPieces(target) * MIL_PER_PIECE) * (1.0 - MIL_PIERCE);
                    return (float) (vanilla + container.getNewDamage() * mil);
                });
    }

    /** Number of military armor pieces the entity wears. */
    public static int militaryPieces(LivingEntity e) {
        int n = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = e.getItemBySlot(slot);
            if (s.is(MilitaryGear.HELMET.get()) || s.is(MilitaryGear.CHEST.get())
                    || s.is(MilitaryGear.LEGS.get()) || s.is(MilitaryGear.BOOTS.get())) n++;
        }
        return n;
    }
}
