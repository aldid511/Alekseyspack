package dev.aleksey.hordes.client;

import dev.aleksey.hordes.loot.LootMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;

/**
 * The chest window of a loot container. While it is searched, its own slots (not the player's) lie under a grey veil
 * with "Searching..." on it; found items show through as they appear and can be taken.
 */
public final class LootScreen extends ContainerScreen {
    private static final int VEIL = 0x90303030, BACKING = 0xC0101010, TEXT = 0xFFE8E0C8;

    public LootScreen(ChestMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!(menu instanceof LootMenu loot) || !loot.searching()) return;
        int x = leftPos + 7, y = topPos + 17, w = 162, h = menu.getRowCount() * 18;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300); // over the items and their counts, under tooltips
        g.fill(x, y, x + w, y + h, VEIL);
        String word = Component.translatable("gui.alekseyshordes.searching").getString();
        int half = font.width(word + "...") / 2;
        int cx = x + w / 2, ty = y + h / 2 - 4;
        g.fill(cx - half - 4, ty - 3, cx + half + 4, ty + 11, BACKING);
        // the dots count up; the word stays put
        g.drawString(font, word + ".".repeat((int) (System.currentTimeMillis() / 400 % 4)), cx - half, ty, TEXT);
        g.pose().popPose();
    }
}
