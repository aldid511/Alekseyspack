package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Thick grey fog while the player has the Gravewarden's dust effect: about 10 blocks of sight. */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class DustFog {
    private static final float NEAR = 0.5f, FAR = 10f;

    private DustFog() {}

    private static boolean dusty() {
        Player p = Minecraft.getInstance().player;
        return p != null && p.hasEffect(ModEntities.DUST);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (!dusty()) return;
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), NEAR));
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), FAR));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void color(ViewportEvent.ComputeFogColor event) {
        if (!dusty()) return;
        event.setRed(0.62f);
        event.setGreen(0.60f);
        event.setBlue(0.55f);
    }
}
