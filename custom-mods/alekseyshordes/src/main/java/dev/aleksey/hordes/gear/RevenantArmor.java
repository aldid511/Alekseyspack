package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.infection.Revenant;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * A Revenant (your body after a death) is tough against bullets and weak to melee.
 * Bullets are cut by the military armor it wears (same per-piece absorb as the armor tiers). Melee is raised.
 * Numbers live in {@link GearTuning}.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class RevenantArmor {
    private RevenantArmor() {}

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || !target.getTags().contains(Revenant.TAG)) return;
        var source = event.getSource();
        if (source.getEntity() == null) return;
        if (source.getDirectEntity() == source.getEntity()) {
            event.setAmount((float) (event.getAmount() * GearTuning.REVENANT_MELEE_MULT));
        } else {
            double absorb = Math.min(GearTuning.MIL_CAP, MilitaryGear.pieces(target) * GearTuning.MIL_PER_PIECE);
            event.setAmount((float) (event.getAmount() * (1.0 - absorb)));
        }
    }
}
