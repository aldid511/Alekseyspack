package dev.aleksey.survival.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.GridContents.Placed;
import dev.aleksey.survival.gear.Place;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The rig and the backpack left of every chest and machine screen, and the clicks on them there and in the gear screen. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID, value = Dist.CLIENT)
public final class SidePanels {
    private SidePanels() {}

    /** The bags to show in this screen, and where. */
    private static List<BagPanel> panels(Screen screen) {
        if (screen instanceof GearScreen gear) return gear.bags();
        if (screen instanceof LootingScreen looting) return looting.bags();
        List<BagPanel> out = new ArrayList<>();
        Player p = Minecraft.getInstance().player;
        if (!(screen instanceof AbstractContainerScreen<?> s) || screen instanceof CreativeModeInventoryScreen || p == null) return out;
        int y = s.getGuiTop();
        for (Place place : new Place[] {Place.BODY, Place.BACK}) {
            ItemStack bag = GearAction.bag(p, place.ordinal());
            if (bag.isEmpty()) continue;
            int width = new BagPanel(place.ordinal(), bag, 0, 0).width;
            BagPanel panel = new BagPanel(place.ordinal(), bag, Math.max(3, s.getGuiLeft() - width - 6), y);
            out.add(panel);
            y += panel.height + 8;
        }
        return out;
    }

    /** Under the item in the hand; the event is moved to the corner of the window's picture. */
    @SubscribeEvent
    public static void draw(ContainerScreenEvent.Render.Background event) {
        var screen = event.getContainerScreen();
        if (screen instanceof GearScreen || screen instanceof LootingScreen) return;
        var g = event.getGuiGraphics();
        for (BagPanel panel : panels(screen)) {
            Look.panel(g, panel.x - 3, panel.y - 2, panel.width + 6, panel.height + 5);
            panel.draw(g, event.getMouseX(), event.getMouseY(), screen.getMenu().getCarried());
        }
    }

    @SubscribeEvent
    public static void tooltip(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> s) || !s.getMenu().getCarried().isEmpty() || ItemMenu.showing(s)) return;
        for (BagPanel panel : panels(s)) {
            Placed on = panel.hovered(event.getMouseX(), event.getMouseY());
            if (on != null) event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, on.stack(), event.getMouseX(), event.getMouseY());
        }
    }

    /** Holding shift or control keeps the old right-click: take half. */
    static boolean menuWanted() { return SurvivalConfig.ITEM_MENU.get() && !Screen.hasShiftDown() && !Screen.hasControlDown(); }

    @SubscribeEvent
    public static void menu(ScreenEvent.Render.Post event) { ItemMenu.draw(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY()); }

    @SubscribeEvent
    public static void noTooltip(net.neoforged.neoforge.client.event.RenderTooltipEvent.Pre event) { if (ItemMenu.showing(Minecraft.getInstance().screen)) event.setCanceled(true); }

    /** Middle of a line of the open item menu, for the pictures test. */
    public static int[] option(int line) { return ItemMenu.spot(line); }

    @SubscribeEvent
    public static void closed(ScreenEvent.Closing event) { ItemMenu.close(); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> s)) return;
        if (ItemMenu.showing(s)) {
            ItemMenu.click(event.getMouseX(), event.getMouseY());
            event.setCanceled(true);
            return;
        }
        for (BagPanel panel : panels(s)) {
            if (!panel.click(event.getMouseX(), event.getMouseY(), event.getButton())) continue;
            event.setCanceled(true);
            return;
        }
        var slot = s.getSlotUnderMouse();
        if (event.getButton() == 1 && slot != null && menuWanted() && s.getMenu().getCarried().isEmpty() && !(s instanceof CreativeModeInventoryScreen)
                && ItemMenu.slot(s, slot, event.getMouseX(), event.getMouseY())) {
            event.setCanceled(true);
            return;
        }
        if (event.getButton() == 0 && Screen.hasControlDown() && slot != null && slot.hasItem() && s.getMenu().getCarried().isEmpty()
                && !(s instanceof CreativeModeInventoryScreen)) {
            PacketDistributor.sendToServer(new GearAction(GearAction.Kind.STOW, 0, s.getMenu().slots.indexOf(slot), 0, false));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        for (BagPanel panel : panels(event.getScreen())) if (panel.over(event.getMouseX(), event.getMouseY())) event.setCanceled(true);
    }

    /** R turns the item in the hand. */
    @SubscribeEvent
    public static void turn(ScreenEvent.KeyPressed.Pre event) {
        if (ItemMenu.showing(event.getScreen())) { // escape or anything else closes the menu, not the screen
            ItemMenu.close();
            event.setCanceled(true);
            return;
        }
        if (event.getKeyCode() != InputConstants.KEY_R || !(event.getScreen() instanceof AbstractContainerScreen<?> s) || s.getMenu().getCarried().isEmpty()
                || panels(s).isEmpty()) return;
        BagPanel.turned = !BagPanel.turned;
        event.setCanceled(true);
    }

    /** Our screens instead of vanilla's inventory and chests. */
    /** FTB's row of buttons sits in the upper left corner, on top of what you wear: not while you search a box. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void noButtons(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof LootingScreen)) return;
        for (var widget : java.util.List.copyOf(event.getListenersList())) if (widget.getClass().getName().startsWith("dev.ftb.")) event.removeListener(widget);
    }

    @SubscribeEvent
    public static void open(ScreenEvent.Opening event) {
        Player p = Minecraft.getInstance().player;
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == InventoryScreen.class && p != null && !p.isCreative()) event.setNewScreen(new GearScreen(p));
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == ContainerScreen.class && p != null && !p.isCreative())
            event.setNewScreen(new LootingScreen(((ContainerScreen) event.getNewScreen()).getMenu(), p.getInventory(), event.getNewScreen().getTitle()));
    }
}
