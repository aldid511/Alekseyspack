package dev.aleksey.hordes.client.scene;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.client.hotzone.HotZoneFx;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Plays what the server's story asks for: the scream and its tremor, the groans, a boss scene or a question. */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class StoryClient {
    /** Seconds the ground trembles, and how far the view shakes at most, in degrees. */
    private static final float SCREAM_SECONDS = 5, SCREAM_SHAKE = 2.2f, GROAN_SECONDS = 2.5f, GROAN_SHAKE = 0.5f;

    private static long shakeStart;
    private static float shakeSeconds, shakeSize;
    private static double lastAngle;

    private StoryClient() {}

    public static void handle(String what, double angle) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        lastAngle = angle;
        if (what.equals("scream")) {
            sound(mc, SoundEvents.WARDEN_ROAR, 24, 4, 0.5f);
            sound(mc, SoundEvents.ENDER_DRAGON_GROWL, 24, 4, 0.5f);
            sound(mc, SoundEvents.GHAST_SCREAM, 32, 4, 0.5f);
            shake(SCREAM_SECONDS, SCREAM_SHAKE);
            ripple(mc, HotZoneFx.Ripple.RED);
        } else if (what.equals("groan")) {
            groan(mc, HotZoneFx.Ripple.VIRUS, 3);
        } else if (what.startsWith("scene:")) {
            for (Scene scene : Scene.values()) if (scene.command().equals(what.substring(6).toLowerCase(Locale.ROOT))) SceneOverlay.play(scene);
        } else if (what.startsWith("ask:")) {
            mc.setScreen(new HomePromptScreen(what.substring(4)));
        }
    }

    static void groanBetweenLines(Scene scene) { groan(Minecraft.getInstance(), scene.ripple(), 1.5f); }

    private static void groan(Minecraft mc, HotZoneFx.Ripple look, float volume) {
        sound(mc, SoundEvents.RAVAGER_ROAR, 24, volume, 0.5f);
        sound(mc, SoundEvents.WARDEN_AMBIENT, 24, volume, 0.5f);
        shake(GROAN_SECONDS, GROAN_SHAKE);
        ripple(mc, look);
    }

    /** From the direction of the tower, some blocks away: loud, but clearly from over there. */
    private static void sound(Minecraft mc, SoundEvent sound, double away, float volume, float pitch) {
        Vec3 at = toward(mc, away);
        mc.level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch, false);
    }

    private static void ripple(Minecraft mc, HotZoneFx.Ripple look) { HotZoneFx.ripple(look, toward(mc, 14)); }

    private static Vec3 toward(Minecraft mc, double away) {
        return mc.player.position().add(Math.cos(lastAngle) * away, 1, Math.sin(lastAngle) * away);
    }

    private static void shake(float seconds, float size) {
        shakeStart = System.nanoTime();
        shakeSeconds = seconds;
        shakeSize = size;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (shakeStart == 0) return;
        float t = (System.nanoTime() - shakeStart) / 1e9f;
        if (t > shakeSeconds) {
            shakeStart = 0;
            return;
        }
        // the game's own "distortion effects" setting and our strength setting both calm it
        float size = shakeSize * (1 - t / shakeSeconds) * Mth.clamp(HotZoneFx.strength() / 0.8f, 0, 1.25f)
                * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        event.setPitch(event.getPitch() + size * Mth.sin(t * 47) * 0.6f);
        event.setYaw(event.getYaw() + size * Mth.sin(t * 39 + 1) * 0.4f);
        event.setRoll(event.getRoll() + size * Mth.sin(t * 31 + 2));
    }
}
