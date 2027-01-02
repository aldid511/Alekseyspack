package dev.aleksey.shots;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * Plays a list of steps in a fresh flat world and saves pictures, so looks can be checked without a player.
 * Steps, one per line, in the file named by -Dshots.script: "/command", "wait TICKS", "shot NAME", "gui on|off", "key x" (press it),
 * "world ID" (first step only: this world type instead of a flat one), "slot 1-9", "use" (right-click), "click TEXT" (press the button with that text; a screen stays open for a "shot" or "click"),
 * "point inv N" / "point menu N" / "point gui X Y" (real mouse onto that slot of yours, of the menu, or that spot of the screen),
 * "xdo ARGS" (real keys and clicks through xdotool, such as "xdo keydown shift click 1 keyup shift"), "have NAME" (prints what you carry, by the server), "point place top" / "point bag N X Y" (gear screen), "closed NAME" (tries to get
 * items into closed inventory slots of the open screen; ClosedSlots), and
 * "dump NAME" (picture, normal sky, depth and camera, to try shaders on outside the game). It quits at the end.
 */
@Mod("hordeshots")
public final class Shots {
    private final Deque<String> steps = new ArrayDeque<>();
    private final Path out = Path.of("shots");
    private boolean started;
    private int wait = 100;
    private String dump;
    private Matrix4f view;

    public Shots() throws IOException {
        Files.createDirectories(out);
        for (String line : Files.readAllLines(Path.of(System.getProperty("shots.script"))))
            if (!line.isBlank() && !line.startsWith("#")) steps.add(line.strip());
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            started = true;
            var world = steps.peek().startsWith("world ") ? ResourceKey.create(Registries.WORLD_PRESET, ResourceLocation.parse(steps.poll().substring(6))) : WorldPresets.FLAT;
            mc.createWorldOpenFlows().createFreshLevel("shots",
                    new LevelSettings("shots", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(4242, world != WorldPresets.FLAT, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(world).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null || dump != null || --wait > 0) return;
        ClosedSlots.report.run();
        ClosedSlots.report = () -> {};
        // Closed before a command or a right-click; a wait leaves it open, or a screen that opens quickly is gone before its "shot".
        boolean onScreen = !steps.isEmpty() && (steps.peek().startsWith("shot ") || steps.peek().startsWith("click ")
                || steps.peek().startsWith("point ") || steps.peek().startsWith("xdo ") || steps.peek().startsWith("closed ") || steps.peek().startsWith("have ")
                || steps.peek().startsWith("wait ") && !(mc.screen instanceof PauseScreen));
        if (mc.screen != null && !onScreen) mc.setScreen(null);
        if (steps.isEmpty()) {
            System.out.println("SHOTS done");
            mc.stop();
            return;
        }
        String step = steps.poll();
        System.out.println("SHOTS " + step + " (" + mc.getFps() + " fps)");
        wait = 2;
        if (step.startsWith("/")) mc.player.connection.sendCommand(step.substring(1));
        else if (step.startsWith("key ")) KeyMapping.click(InputConstants.getKey("key.keyboard." + step.substring(4)));
        else if (step.startsWith("wait ")) wait = Integer.parseInt(step.substring(5));
        else if (step.startsWith("gui ")) mc.options.hideGui = step.endsWith("off");
        else if (step.startsWith("slot ")) mc.player.getInventory().selected = Integer.parseInt(step.substring(5)) - 1;
        else if (step.equals("use")) use(mc);
        else if (step.startsWith("click ")) click(mc, step.substring(6));
        else if (step.startsWith("point ")) point(mc, step.substring(6));
        else if (step.startsWith("xdo ")) xdo(step.substring(4));
        else if (step.startsWith("closed ")) wait = ClosedSlots.check(mc, step.substring(7));
        else if (step.startsWith("have ")) wait = ClosedSlots.have(mc, step.substring(5));
        else if (step.equals("keys")) System.out.println("SHOTS KEYS " + java.util.Arrays.stream(mc.options.keyMappings).filter(k -> !k.isUnbound())
                .map(k -> k.getTranslatedKeyMessage().getString() + "=" + k.getName()).sorted().toList());
        else if (step.startsWith("dump ")) dump = step.substring(5);
        else if (step.startsWith("shot ")) {
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(out.resolve(step.substring(5) + ".png"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        } else throw new IllegalArgumentException(step);
    }

    private static void use(Minecraft mc) {
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        else if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) mc.gameMode.interact(mc.player, hit.getEntity(), InteractionHand.MAIN_HAND);
        else mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
    }

    private static void click(Minecraft mc, String text) {
        if (mc.screen != null) for (var child : mc.screen.children()) {
            if (child instanceof AbstractButton b && b.getMessage().getString().equals(text)) {
                b.onPress();
                return;
            }
        }
        System.out.println("SHOTS no button " + text + " on " + mc.screen);
    }

    private static void point(Minecraft mc, String where) {
        String[] w = where.split(" ");
        int x, y;
        if (w[0].equals("gui")) {
            x = Integer.parseInt(w[1]);
            y = Integer.parseInt(w[2]);
        } else if (List.of("place", "bag", "tab", "line", "med", "option", "craft", "trash", "page").contains(w[0])) {
            int[] at = w[0].equals("option") ? dev.aleksey.survival.client.SidePanels.option(Integer.parseInt(w[1])) : mc.screen instanceof dev.aleksey.survival.client.Spots gear ? gear.spot(w) : new int[2];
            x = at[0];
            y = at[1];
        } else {
            if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) {
                System.out.println("SHOTS no slots to point at on " + mc.screen);
                return;
            }
            int n = Integer.parseInt(w[1]);
            Slot slot = w[0].equals("menu") ? screen.getMenu().slots.get(n)
                    : screen.getMenu().slots.stream().filter(s -> ClosedSlots.index(s) == n).findFirst().orElseThrow();
            x = screen.getGuiLeft() + slot.x + 8;
            y = screen.getGuiTop() + slot.y + 8;
        }
        double scale = mc.getWindow().getGuiScale();
        xdo("mousemove " + (int) (mc.getWindow().getX() + x * scale) + " " + (int) (mc.getWindow().getY() + y * scale));
    }

    private static void xdo(String args) {
        try {
            List<String> command = new ArrayList<>(List.of("xdotool"));
            command.addAll(List.of(args.split(" ")));
            int code = new ProcessBuilder(command).inheritIO().start().waitFor();
            if (code != 0) System.out.println("SHOTS xdotool failed: " + code);
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private void render(RenderLevelStageEvent event) {
        if (dump == null) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        try {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                view = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
                save(main, "-sky.png");
            } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && view != null) {
                save(main, "-color.png");
                FloatBuffer depth = BufferUtils.createFloatBuffer(main.width * main.height);
                RenderSystem.bindTexture(main.getDepthTextureId());
                GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
                GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depth);
                try (NativeImage image = new NativeImage(main.width, main.height, false)) {
                    for (int y = 0; y < main.height; y++) for (int x = 0; x < main.width; x++) {
                        int v = (int) (depth.get((main.height - 1 - y) * main.width + x) * 16777215.0);
                        image.setPixelRGBA(x, y, 0xFF000000 | v); // red = low, green = middle, blue = high byte
                    }
                    image.writeToFile(out.resolve(dump + "-depth.png"));
                }
                var cam = event.getCamera().getPosition();
                StringBuilder s = new StringBuilder("{\"cam\":[" + cam.x + "," + cam.y + "," + cam.z + "],\"yaw\":" + event.getCamera().getYRot() + ",\"toWorld\":[");
                float[] m = view.get(new float[16]);
                for (int i = 0; i < 16; i++) s.append(i == 0 ? "" : ",").append(m[i]);
                Files.writeString(out.resolve(dump + ".json"), s + "]}");
                view = null;
                dump = null;
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void save(RenderTarget main, String end) throws IOException {
        try (NativeImage image = Screenshot.takeScreenshot(main)) {
            image.writeToFile(out.resolve(dump + end));
        }
    }
}
