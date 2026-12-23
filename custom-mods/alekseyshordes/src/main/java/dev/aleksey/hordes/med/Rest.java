package dev.aleksey.hordes.med;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;

/**
 * A full night's sleep is the free, slow answer to everything but bleeding and infection: blacked-out limbs come back
 * weak and wounds close a bit. Without it a new player with a dead arm would be stuck until surgical kits (H3).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Rest {
    private Rest() {}

    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isSleepingLongEnough()) return;
        TriageBody body = TriageBody.of(p);
        if (body == null) return;
        body.restoreBlacked(7, 0.25f);
        body.healEach(0.3f);
        body.commit();
    }
}
