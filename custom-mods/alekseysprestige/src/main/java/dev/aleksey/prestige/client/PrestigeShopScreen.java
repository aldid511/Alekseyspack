package dev.aleksey.prestige.client;

import dev.aleksey.prestige.net.BuyPerkPayload;
import dev.aleksey.prestige.net.PrestigeSyncPayload;
import dev.aleksey.prestige.perk.Perk;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** The shop: spend prestige points on perks. Placeholder look, one list grouped by tab. */
public class PrestigeShopScreen extends Screen {
    private static final int PW = 260;
    private static final int ROW = 24;

    public PrestigeShopScreen() {
        super(Component.literal("Prestige shop"));
    }

    @Override
    protected void init() {
        int px = (width - PW) / 2;
        int y = topOfList() + 12;
        Perk.Tab current = null;
        for (Perk perk : Perk.values()) {
            if (perk.tab != current) {
                current = perk.tab;
                y += 12;
            }
            final int ordinal = perk.ordinal();
            addRenderableWidget(Button.builder(Component.literal("Buy"),
                            b -> PacketDistributor.sendToServer(new BuyPerkPayload(ordinal)))
                    .bounds(px + PW - 46, y, 36, 18).build());
            y += ROW;
        }
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.setScreen(new PrestigeScreen()))
                .bounds(px + 10, height / 2 + panelHeight() / 2 - 26, 50, 18).build());
    }

    private int panelHeight() {
        return 40 + Perk.values().length * ROW + 2 * 12 + 36;
    }

    private int topOfList() {
        return height / 2 - panelHeight() / 2 + 16;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        PrestigeSyncPayload s = PrestigeState.get();
        int px = (width - PW) / 2;
        int top = height / 2 - panelHeight() / 2;
        g.fill(px - 2, top - 2, px + PW + 2, top + panelHeight() + 2, 0xFF5B2A7A);
        g.fill(px, top, px + PW, top + panelHeight(), 0xFF120E1C);
        g.drawCenteredString(font, "Prestige shop", px + PW / 2, top + 6, 0xFFE8B84A);
        g.drawString(font, "Prestige points: " + s.points(), px + 10, top + 6 + 12, 0xFF9CC4FF, true);

        int y = topOfList() + 12;
        Perk.Tab current = null;
        Perk hovered = null;
        for (Perk perk : Perk.values()) {
            if (perk.tab != current) {
                current = perk.tab;
                g.drawString(font, perk.tab.label, px + 10, y + 2, 0xFFE8B84A, true);
                y += 12;
            }
            int level = s.perks().length > perk.ordinal() ? s.perks()[perk.ordinal()] : 0;
            boolean maxed = level >= perk.maxLevel();
            g.fill(px + 8, y - 1, px + PW - 8, y + ROW - 5, 0xFF2C2640);
            g.drawString(font, perk.displayName + "  " + level + "/" + perk.maxLevel(), px + 12, y + 1, 0xFFFFFFFF, true);
            String price = maxed ? "Maxed" : "Cost: " + perk.costOfNext(level);
            g.drawString(font, price, px + 12, y + 10, maxed ? 0xFF88FF88 : 0xFFCCCCCC, true);
            if (mouseX >= px + 8 && mouseX < px + PW - 52 && mouseY >= y - 1 && mouseY < y + ROW - 5) hovered = perk;
            y += ROW;
        }
        super.render(g, mouseX, mouseY, partialTick);
        if (hovered != null) g.renderTooltip(font, Component.literal(hovered.description), mouseX, mouseY);
    }
}
