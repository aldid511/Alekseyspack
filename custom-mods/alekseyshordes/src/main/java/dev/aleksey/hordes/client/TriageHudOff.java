package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

/** Hides Triage's body figure and symptom overlay, now that its body system is off. */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class TriageHudOff {
    private TriageHudOff() {}

    @SubscribeEvent
    public static void onLayer(RenderGuiLayerEvent.Pre event) {
        var id = event.getName();
        if (id.getNamespace().equals("triage") && (id.getPath().equals("body") || id.getPath().equals("symptoms"))) {
            event.setCanceled(true);
        }
    }
}
