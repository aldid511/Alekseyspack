package dev.aleksey.hordes.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaMap;
import dev.aleksey.hordes.atlanta.MapPicture;
import dev.aleksey.hordes.atlanta.MapPieces;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** The map of Atlanta as far as its pieces have been found. Opens with its key, or by reading a piece. */
public class MapScreen extends Screen {
    static final KeyMapping KEY = new KeyMapping("key.alekseyshordes.map", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.alekseyshordes");
    private static final ResourceLocation TEXTURE = AlekseysHordes.id("atlanta_map");
    private static final int PIECE = MapPicture.SIZE / MapPieces.SIDE;
    /** -1 = this world has no map. */
    private static int known = -1;
    private static boolean painted;

    private MapScreen() { super(Component.translatable("screen.alekseyshordes.map", Integer.bitCount(known), MapPieces.COUNT)); }

    public static void receive(int mask, boolean open) {
        known = mask;
        if (open) show();
    }

    private static void show() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (known < 0) {
            mc.player.displayClientMessage(Component.translatable("message.alekseyshordes.map.none"), true);
            return;
        }
        if (!painted) {
            int[] dots = MapPicture.paint();
            NativeImage image = new NativeImage(MapPicture.SIZE, MapPicture.SIZE, false);
            for (int y = 0; y < MapPicture.SIZE; y++) {
                for (int x = 0; x < MapPicture.SIZE; x++) {
                    int c = dots[y * MapPicture.SIZE + x];
                    image.setPixelRGBA(x, y, c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255); // stored blue first
                }
            }
            mc.getTextureManager().register(TEXTURE, new DynamicTexture(image));
            painted = true;
        }
        mc.setScreen(new MapScreen());
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int cell = (height - 40) / MapPieces.SIDE, side = cell * MapPieces.SIDE, left = (width - side) / 2, top = 24;
        int half = AtlantaMap.get().data.get("half").getAsInt();
        g.drawCenteredString(font, title, width / 2, 8, 0xFFE8D9A8);
        g.fill(left - 3, top - 3, left + side + 3, top + side + 3, 0xFF4A3B28);
        for (int i = 0; i < MapPieces.COUNT; i++) {
            int x = left + i % MapPieces.SIDE * cell, y = top + i / MapPieces.SIDE * cell;
            if ((known & 1 << i) != 0) {
                g.blit(TEXTURE, x, y, cell, cell, i % MapPieces.SIDE * PIECE, i / MapPieces.SIDE * PIECE, PIECE, PIECE, MapPicture.SIZE, MapPicture.SIZE);
            } else {
                g.fill(x, y, x + cell, y + cell, 0xFF6B5A40);
                g.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, 0xFF85714F);
                g.drawCenteredString(font, MapPieces.label(i), x + cell / 2, y + cell / 2 - 4, 0xFFC9B68C);
            }
        }
        JsonObject data = AtlantaMap.get().data;
        for (String list : new String[] {"cities", "towns"}) {
            for (JsonElement e : data.getAsJsonArray(list)) {
                JsonObject o = e.getAsJsonObject();
                name(g, o.get("name").getAsString(), o.get("x").getAsInt(), o.get("z").getAsInt(), left, top, side, half);
            }
        }
        for (var place : data.getAsJsonObject("places").entrySet()) {
            if (place.getKey().equals("beacon")) continue;
            var at = place.getValue().getAsJsonArray();
            name(g, Component.translatable("screen.alekseyshordes.map." + place.getKey()).getString(), at.get(0).getAsInt(), at.get(1).getAsInt() - (place.getKey().equals("power_plant") ? 420 : 0), left, top, side, half); // clear of the airport's name
        }
        var player = minecraft.player;
        if (player != null) {
            int x = left + (int) Math.clamp((player.getX() + half) * side / (2 * half), 2, side - 3);
            int y = top + (int) Math.clamp((player.getZ() + half) * side / (2 * half), 2, side - 3);
            g.fill(x - 3, y - 3, x + 3, y + 3, 0xFFFFFFFF); // you are here, on a found piece or not
            g.fill(x - 2, y - 2, x + 2, y + 2, 0xFFD02020);
        }
        g.drawCenteredString(font, Component.translatable("screen.alekseyshordes.map.legend"), width / 2, top + side + 5, 0xFFB8AA88);
    }

    /** A name under its place, if that piece of the map is known. */
    private void name(GuiGraphics g, String text, int x, int z, int left, int top, int side, int half) {
        int col = Math.clamp((x + half) * MapPieces.SIDE / (2 * half), 0, MapPieces.SIDE - 1), row = Math.clamp((z + half) * MapPieces.SIDE / (2 * half), 0, MapPieces.SIDE - 1);
        if ((known & 1 << row * MapPieces.SIDE + col) == 0) return;
        g.drawCenteredString(font, text, left + (x + half) * side / (2 * half), top + (z + half) * side / (2 * half) + 3, 0xFFFFF4D0);
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) { event.register(KEY); }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            while (KEY.consumeClick()) show();
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { known = -1; }
    }
}
