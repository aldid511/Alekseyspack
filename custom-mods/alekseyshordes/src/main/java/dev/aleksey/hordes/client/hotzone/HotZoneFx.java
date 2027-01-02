package dev.aleksey.hordes.client.hotzone;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.hotzone.HotZonePayload;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * How a hot zone looks. Client side only: it repaints the finished picture and never touches the world, and it runs
 * before the hand is drawn, so the gun stays as it is. The server switches it on near a real zone ({@link #receive});
 * /hotzone (HotZoneCommand) shows each part anywhere.
 * The drawing itself is in shaders/core/hotzone.fsh.
 */
public final class HotZoneFx {
    /** The parts you can switch one by one. */
    enum Part { SKY, FOG, LIGHT, COLORS }

    enum Sun {
        AMBER(1.0f, 0.55f, 0.12f), RED(1.0f, 0.16f, 0.07f), VIOLET(0.72f, 0.25f, 1.0f);

        final Vector3f color;
        Sun(float r, float g, float b) { color = new Vector3f(r, g, b); }
    }

    /** How their world covers the sun: rising in front of it, a full ring of light, or hanging over your head. */
    enum Eclipse {
        LOOMING(0.44f, -0.74f, 30, 1), RING(0, 0, 38, 0.6f), OVERHEAD(0.15f, 0.82f, 13, 1.35f);

        final float right, up, sunHeight, size;
        Eclipse(float right, float up, float sunHeight, float size) {
            this.right = right;
            this.up = up;
            this.sunHeight = sunHeight;
            this.size = size;
        }
    }

    /** Aleksey's picks: virus green near a strong blighted, red when it screams. */
    public enum Ripple { VIRUS, RED, SHIFTING }

    /** Blocks on each side of the border over which the two worlds slide past each other. */
    private static final double SLIDE = 3;
    /** Blocks outside the border where colors start to shift. */
    private static final double EDGE = 24;
    private static final float RIPPLE_SECONDS = 4.2f;
    private static final float PULSE_SECONDS = 3.4f;
    private static final float CROSS_SECONDS = 3.5f;

    private static final Map<Part, Float> shown = new EnumMap<>(Part.class);
    static final Map<Part, Boolean> on = new EnumMap<>(Part.class);
    static float strength = 0.8f;
    static boolean bend = true;
    static Sun sun = Sun.AMBER;
    /** How near their world looks inside a zone, 0..1. */
    static float near = 0.4f;
    /** How green the nights outside have become, 0..1, and whether it is a horde night (red). */
    static float week;
    static boolean hordeNight;
    private static float nearShown = near, weekShown, hordeShown;
    static Eclipse eclipse = Eclipse.OVERHEAD;
    static Ripple ripple = Ripple.VIRUS;
    /** Middle of the test zone, null = you are inside one wherever you stand. */
    static Vec3 zone;
    static double zoneRadius;
    /** The server says we are at a real zone; its border moves to this radius. Fading = we just left it. */
    private static boolean real, fading;
    private static double realRadius;
    private static Vec3 rippleAt, pulseAt;
    private static long rippleStart, pulseStart, crossStart;
    private static float sunYaw;

    private static ShaderInstance shader;
    private static RenderTarget picture, normalSky;
    private static long lastFrame;

    private HotZoneFx() {}

    static { off(); }

    static void off() {
        for (Part p : Part.values()) {
            on.put(p, false);
            shown.put(p, 0f);
        }
        zone = null;
        rippleAt = pulseAt = null;
        crossStart = 0;
        week = weekShown = hordeShown = 0;
        hordeNight = false;
    }

    /** Turns a part on or off; it fades over a second. The eclipse comes up in front of you. */
    static void set(Part part, boolean value) {
        if (part == Part.SKY && value && !on.get(part)) faceSun();
        on.put(part, value);
    }

    /** The server's word on the hot zones. Of a real one you see the picked look: their world rising behind its tower, an amber sun. */
    public static void receive(HotZonePayload told) {
        Vec3 at = new Vec3(told.x(), told.y(), told.z());
        switch (told.what()) {
            case HotZonePayload.ZONE -> {
                if (!real) {
                    zoneRadius = told.radius();
                    eclipse = Eclipse.LOOMING;
                    sun = Sun.AMBER;
                    for (Part p : Part.values()) set(p, true);
                    Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                    sunYaw = (float) Math.toDegrees(Math.atan2(cam.x - at.x, at.z - cam.z));
                }
                real = true;
                fading = false;
                zone = at;
                realRadius = told.radius();
            }
            case HotZonePayload.NONE -> {
                if (!real) return;
                for (Part p : Part.values()) set(p, false);
                real = false;
                fading = true;
            }
            case HotZonePayload.GREEN -> ripple(Ripple.VIRUS, at);
            case HotZonePayload.RED -> ripple(Ripple.RED, at);
            case HotZonePayload.PULSE -> pulse(at);
            default -> { }
        }
    }

    static void faceSun() { sunYaw = Minecraft.getInstance().gameRenderer.getMainCamera().getYRot(); }

    public static void ripple(Ripple look, Vec3 at) {
        ripple = look;
        rippleAt = at;
        rippleStart = System.nanoTime();
    }

    /** The boss's death: a pulse that shows the normal world for a moment. Only the look; it kills nothing. */
    static void pulse(Vec3 at) {
        pulseAt = at;
        pulseStart = System.nanoTime();
    }

    /** Plays the crossing without walking. */
    static void cross() { crossStart = System.nanoTime(); }

    /** The /hotzone strength setting, 0..1; the boss scenes follow it. */
    public static float strength() { return strength; }

    private static float seconds(long since) { return (System.nanoTime() - since) / 1e9f; }

    /** 0 = normal world, 1 = in the zone, between = on the border. */
    private static float crossing(Vec3 cam) {
        if (crossStart != 0) {
            float t = seconds(crossStart) / CROSS_SECONDS;
            if (t < 1) return Mth.clamp(t * t * (3 - 2 * t), 0.001f, 0.999f);
            crossStart = 0;
        }
        if (zone == null) return anyPart() ? 1 : 0;
        return (float) Mth.clamp((depthInZone(cam) + SLIDE) / (2 * SLIDE), 0, 1);
    }

    private static double depthInZone(Vec3 cam) { return zoneRadius - Math.hypot(cam.x - zone.x, cam.z - zone.z); }

    /** Asked while the level is drawn. */
    public static boolean hidesClouds() {
        return shader != null && shown(Part.SKY) * strength > 0.3f
                && crossing(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 0.5f;
    }

    private static float shown(Part part) { return shown.get(part); }

    private static boolean anything() {
        if (shader == null || strength <= 0) return false;
        if (rippleAt != null || pulseAt != null || weekShown > 0 || hordeShown > 0) return true;
        return anyPart();
    }

    private static boolean anyPart() {
        for (float f : shown.values()) if (f > 0) return true;
        return false;
    }

    /** Vanilla effects that blind you win over ours. */
    private static boolean clearView(Camera camera) {
        return camera.getFluidInCamera() == FogType.NONE;
    }

    private static void step() {
        long now = System.nanoTime();
        float dt = Math.min((now - lastFrame) / 1e9f, 0.1f);
        lastFrame = now;
        for (Part p : Part.values()) shown.put(p, Mth.clamp(shown.get(p) + (on.get(p) ? dt : -dt), 0f, 1f));
        if (real) zoneRadius = approach(zoneRadius, realRadius, dt * Math.max(2, Math.abs(realRadius - zoneRadius) * 0.5));
        else if (fading && !anyPart()) { // only now: without a middle the whole world counts as a zone
            zone = null;
            fading = false;
        }
        nearShown = Mth.approach(nearShown, near, dt * 0.25f);
        weekShown = Mth.approach(weekShown, week, dt * 0.5f);
        hordeShown = Mth.approach(hordeShown, hordeNight ? 1 : 0, dt * 0.5f);
        if (rippleAt != null && seconds(rippleStart) > RIPPLE_SECONDS) rippleAt = null;
        if (pulseAt != null && seconds(pulseStart) > PULSE_SECONDS) pulseAt = null;
    }

    private static double approach(double from, double to, double step) { return from < to ? Math.min(to, from + step) : Math.max(to, from - step); }

    private static void uniforms(RenderLevelStageEvent event, int skyPass) {
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f toWorld = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        shader.safeGetUniform("ToWorld").set(toWorld);
        shader.safeGetUniform("Cam").set((float) (cam.x % 4096), (float) cam.y, (float) (cam.z % 4096));
        shader.safeGetUniform("Time").set((System.currentTimeMillis() % 3_600_000L) / 1000f);
        shader.safeGetUniform("SkyPass").set(skyPass);
        shader.safeGetUniform("Strength").set(strength);
        shader.safeGetUniform("Bend").set(bend ? 1f : 0f);
        shader.safeGetUniform("Sky").set(shown(Part.SKY));
        shader.safeGetUniform("Fog").set(clearView(event.getCamera()) ? shown(Part.FOG) : 0f);
        shader.safeGetUniform("Light").set(shown(Part.LIGHT));
        shader.safeGetUniform("Colors").set(shown(Part.COLORS));
        shader.safeGetUniform("Edge").set(zone == null ? 0f : (float) Mth.clamp(1 + depthInZone(cam) / EDGE, 0, 1));
        shader.safeGetUniform("Cross").set(crossing(cam));
        shader.safeGetUniform("Planet").set(Math.min(Mth.lerp(nearShown, 0.35f, 1.0f) * eclipse.size, 1.2f));
        shader.safeGetUniform("Hang").set(eclipse.right, eclipse.up);
        shader.safeGetUniform("Week").set(weekShown);
        shader.safeGetUniform("Horde").set(hordeShown);
        shader.safeGetUniform("Night").set(night(event.getPartialTick().getGameTimeDeltaPartialTick(false)));
        Vec3 s = Vec3.directionFromRotation(-eclipse.sunHeight, sunYaw);
        shader.safeGetUniform("SunDir").set((float) s.x, (float) s.y, (float) s.z);
        shader.safeGetUniform("SunColor").set(sun.color.x, sun.color.y, sun.color.z);
        Vec3 r = rippleAt == null ? Vec3.ZERO : rippleAt.subtract(cam);
        shader.safeGetUniform("RippleAt").set((float) r.x, (float) r.y, (float) r.z);
        shader.safeGetUniform("RippleAge").set(rippleAt == null ? -1f : seconds(rippleStart));
        shader.safeGetUniform("RippleLook").set(ripple.ordinal());
        Vec3 u = pulseAt == null ? Vec3.ZERO : pulseAt.subtract(cam);
        shader.safeGetUniform("PulseAt").set((float) u.x, (float) u.y, (float) u.z);
        shader.safeGetUniform("PulseAge").set(pulseAt == null ? -1f : seconds(pulseStart));
    }

    /** 0 = day, 1 = night. */
    private static float night(float partialTick) {
        float sunHeight = Mth.cos(Minecraft.getInstance().level.getTimeOfDay(partialTick) * Mth.TWO_PI);
        return Mth.clamp((0.12f - sunHeight) / 0.30f, 0, 1);
    }

    /** A copy of the picture so far, with its depth if asked. */
    private static RenderTarget copy(RenderTarget into, RenderTarget main, boolean depth) {
        if (into == null) {
            into = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            into.setFilterMode(GL11.GL_LINEAR);
        }
        if (into.width != main.width || into.height != main.height) into.resize(main.width, main.height, Minecraft.ON_OSX);
        if (main.isStencilEnabled() && !into.isStencilEnabled()) into.enableStencil(); // depth only copies between equal formats
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, into.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                GL11.GL_COLOR_BUFFER_BIT | (depth ? GL11.GL_DEPTH_BUFFER_BIT : 0), GL11.GL_NEAREST);
        main.bindWrite(false);
        return into;
    }

    private static void draw(boolean blend) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        if (blend) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        } else {
            RenderSystem.disableBlend();
        }
        RenderSystem.setShader(() -> shader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.addVertex(-1, -1, 0);
        b.addVertex(1, -1, 0);
        b.addVertex(1, 1, 0);
        b.addVertex(-1, 1, 0);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void shaders(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), AlekseysHordes.id("hotzone"), DefaultVertexFormat.POSITION),
                    s -> shader = s);
        }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void render(RenderLevelStageEvent event) {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                step();
                if (!anything() || !clearView(event.getCamera())) return;
                float cross = crossing(event.getCamera().getPosition());
                if (weekShown > 0 || hordeShown > 0) {
                    uniforms(event, 2);
                    draw(true);
                }
                if (cross <= 0 || shown(Part.SKY) <= 0) return;
                RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
                if (cross < 1 || pulseAt != null) normalSky = copy(normalSky, main, false);
                uniforms(event, 1);
                draw(true);
            } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && anything()) {
                RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
                picture = copy(picture, main, true);
                RenderSystem.setShaderTexture(0, picture.getColorTextureId());
                RenderSystem.setShaderTexture(1, picture.getDepthTextureId());
                RenderSystem.setShaderTexture(2, (normalSky == null ? picture : normalSky).getColorTextureId());
                uniforms(event, 0);
                draw(false);
            }
        }

        /** The far edge of the land fades into this color, so it has to match the zone's fog and the sick nights. */
        @SubscribeEvent
        public static void fogColor(ViewportEvent.ComputeFogColor event) {
            if (shader == null || !clearView(event.getCamera())) return;
            float dark = Math.max(weekShown, hordeShown) * 0.85f * strength;
            if (dark > 0) tint(event, dark * night((float) event.getPartialTick()),
                    Mth.lerp(hordeShown, 0.05f, 0.30f), Mth.lerp(hordeShown, 0.17f, 0.025f), Mth.lerp(hordeShown, 0.05f, 0.02f));
            float a = Math.max(shown(Part.SKY), shown(Part.FOG)) * strength;
            if (a > 0) tint(event, a * crossing(event.getCamera().getPosition()), 0.208f, 0.336f, 0.112f);
        }

        private static void tint(ViewportEvent.ComputeFogColor event, float a, float red, float green, float blue) {
            event.setRed(Mth.lerp(a, event.getRed(), red));
            event.setGreen(Mth.lerp(a, event.getGreen(), green));
            event.setBlue(Mth.lerp(a, event.getBlue(), blue));
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
            off();
            real = fading = false;
        }
    }
}
