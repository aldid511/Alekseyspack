package dev.aleksey.prestige.client;

import dev.aleksey.prestige.net.PrestigeRequestPayload;
import dev.aleksey.prestige.net.PrestigeSyncPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** The prestige window: expanded XP bar, info fields, the red Prestige button and the point balance. */
public class PrestigeScreen extends Screen {
    private static final int PW = 230;
    private static final int PH = 212;

    private final PrestigeUi.Bar bar = new PrestigeUi.Bar();

    public PrestigeScreen() {
        super(Component.translatable("gui.alekseysprestige.title"));
    }

    @Override
    protected void init() {
        int px = (width - PW) / 2;
        int py = (height - PH) / 2;
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("Shop"),
                b -> minecraft.setScreen(new PrestigeShopScreen())).bounds(px + PW - 56, py + 4, 48, 14).build());
        addRenderableWidget(new PrestigeUi.RedButton(px + 10, py + 112, PW - 20, 20,
                Component.translatable("gui.alekseysprestige.button").withStyle(s -> s.withBold(true)),
                font, 1.0f, b -> {
                    PacketDistributor.sendToServer(new PrestigeRequestPayload());
                    onClose();
                }));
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
        int py = (height - PH) / 2;

        // window
        g.fill(px - 2, py - 2, px + PW + 2, py + PH + 2, 0xFF5B2A7A);
        g.fill(px, py, px + PW, py + PH, 0xFF120E1C);

        g.drawCenteredString(font, Component.translatable("gui.alekseysprestige.title"), px + PW / 2, py + 6, 0xFFE8B84A);
        g.drawCenteredString(font, Component.translatable("gui.alekseysprestige.experience", s.xp(), s.xpNeeded()),
                px + PW / 2, py + 20, 0xFFFFFFFF);
        int barX = px + 10;
        int barY = py + 33;
        int barW = PW - 20;
        int barH = 14;
        bar.draw(g, barX, barY, barW, barH, PrestigeState.fraction());

        PrestigeUi.drawField(g, font, px + 10, py + 54, PW - 20, 16,
                Component.translatable("gui.alekseysprestige.count"), String.valueOf(s.rank()));
        PrestigeUi.drawField(g, font, px + 10, py + 72, PW - 20, 16,
                Component.translatable("gui.alekseysprestige.tier"), s.highestTier() + " (" + s.currentTier() + ")");
        PrestigeUi.drawField(g, font, px + 10, py + 90, PW - 20, 16,
                Component.translatable("gui.alekseysprestige.earned"), String.valueOf(s.earnedPreview()));

        PrestigeUi.drawBigBlueField(g, font, px + 10, py + 138, PW - 20, 62,
                Component.translatable("gui.alekseysprestige.points"), String.valueOf(s.points()));

        super.render(g, mouseX, mouseY, partialTick);

        if (mouseX >= barX && mouseX < barX + barW && mouseY >= barY && mouseY < barY + barH) {
            g.renderTooltip(font, Component.translatable("gui.alekseysprestige.hover_xp", s.xp(), s.xpNeeded()),
                    mouseX, mouseY);
        }
    }
}
