package dev.aleksey.survival.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** What a concussion does to eyes and ears: the view blurs in waves, and every sound is dull. The sway is in ClientEvents. */
final class Daze {
    /** Share of the volume that is left at the worst. */
    private static final float DULL = 0.3f, MAX_BLUR = 7f;
    private static float shown, volume = 1f;

    private Daze() {}

    /** Every client tick. Changes what you hear, never the setting. */
    static void tick(Minecraft mc) {
        float now = ClientBody.daze();
        if (now > 0.5f && shown < 0.1f && mc.player != null) mc.player.playSound(SoundEvents.BELL_RESONATE, 1f, 2f); // the ringing
        shown += Mth.clamp(now - shown, -0.05f, 0.25f);
        // a lost head only blurs: dull ears for hours would be no fun
        float hear = ClientBody.on() && ClientBody.get("concussion") > 0 ? 1f - (1f - DULL) * shown : 1f;
        hear = volume + Mth.clamp(hear - volume, -0.1f, 0.05f);
        if (hear == volume && hear == 1f) return;
        volume = hear;
        mc.getSoundManager().updateSourceVolume(SoundSource.MASTER, mc.options.getSoundSourceVolume(SoundSource.MASTER) * volume);
    }

    /** Back to normal at once, on leaving a world. */
    static void clear(Minecraft mc) {
        shown = 0f;
        if (volume == 1f) return;
        volume = 1f;
        mc.getSoundManager().updateSourceVolume(SoundSource.MASTER, mc.options.getSoundSourceVolume(SoundSource.MASTER));
    }

    /** Under the whole HUD, so the bars and words stay sharp. The same blur as behind a menu. */
    static void blur(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        float wave = 0.65f + 0.35f * Mth.sin(System.currentTimeMillis() % 100000 / 1000f * 2.2f), radius = MAX_BLUR * shown * wave;
        if (radius < 1f || mc.gameRenderer.blurEffect == null || mc.screen != null) return;
        g.flush();
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        mc.gameRenderer.blurEffect.setUniform("Radius", radius);
        mc.gameRenderer.blurEffect.process(delta.getGameTimeDeltaTicks());
        mc.getMainRenderTarget().bindWrite(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
