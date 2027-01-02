package dev.aleksey.hordes.melee.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.melee.Family;
import dev.aleksey.hordes.melee.Melee;
import dev.aleksey.hordes.melee.Reach;
import dev.aleksey.hordes.melee.SwingPayload;
import dev.aleksey.hordes.melee.Swings;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The attack button with a melee weapon: press draws back, letting go swings ({@link Swings}). With the crosshair on a
 * block and nobody in front, the button mines as always. A press during the pause after a swing waits for its end.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class SwingClient {
    /** Degrees around the crosshair in which a monster counts as meant while the crosshair is on a block. */
    private static final double MEANT = 60;

    private static long clock, pressed = -1, ready;
    private static Item weapon;

    private SwingClient() {}

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null) return;
        if (pressed < 0) {
            Family family = Melee.family(p.getMainHandItem());
            if (family == null || p.isSpectator() || p.isUsingItem() || !p.connection.hasChannel(SwingPayload.TYPE) || !meant(mc, p, family)) return;
            pressed = Math.max(clock, ready);
            weapon = p.getMainHandItem().getItem();
            send(p, SwingPayload.PRESS);
        }
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    private static boolean meant(Minecraft mc, LocalPlayer p, Family family) {
        HitResult at = mc.hitResult;
        if (at instanceof EntityHitResult e && at.getType() == HitResult.Type.ENTITY) return e.getEntity() instanceof LivingEntity && !(e.getEntity() instanceof ArmorStand);
        if (at == null || at.getType() == HitResult.Type.MISS) return true;
        if (mc.gameMode.isDestroying()) return false;
        ItemStack stack = p.getMainHandItem();
        return !Reach.targets(p, Reach.blocks(p, stack, family), Math.min(MEANT, family.get().arc().get()), 1, family == Family.SPEAR).isEmpty();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        clock++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (pressed < 0) return;
        if (p == null) {
            pressed = -1;
            return;
        }
        Family family = Melee.family(p.getMainHandItem());
        if (family == null || weapon != p.getMainHandItem().getItem() || mc.screen != null || !p.isAlive()) {
            pressed = -1;
            send(p, SwingPayload.CANCEL);
            return;
        }
        if (mc.options.keyAttack.isDown() || clock < pressed) return;
        int what = clock - pressed >= family.get().hold().get() ? SwingPayload.HELD : SwingPayload.QUICK;
        pressed = -1;
        ready = clock + Swings.pause(p);
        send(p, what);
    }

    private static void send(LocalPlayer p, int what) {
        PacketDistributor.sendToServer(new SwingPayload(what));
        SwingAnim.set(p.getId(), what);
    }

    /** What the server says about a player's swing. */
    public static void show(int player, int what) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && p.getId() == player) pressed = -1;
        SwingAnim.set(player, what);
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        pressed = -1;
        ready = 0;
        SwingAnim.clear();
    }

    private static Matrix4f pose;
    private static Matrix3f normal;

    /** Both hands are drawn from one pose, main hand first: put it back before the other one. */
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || event.isCanceled()) return;
        var last = event.getPoseStack().last();
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            pose = new Matrix4f(last.pose());
            normal = new Matrix3f(last.normal());
            SwingAnim.hand(p, event.getPoseStack());
        } else if (pose != null) {
            last.pose().set(pose);
            last.normal().set(normal);
            pose = null;
        }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Layers {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(AlekseysHordes.id("swing"), SwingClient::bar);
        }
    }

    /** Under the crosshair: fills while you hold, gold when the strong swing is ready; gray while you recover. */
    private static void bar(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        Family family = Melee.family(p.getMainHandItem());
        if (family == null) return;
        float t = clock + delta.getGameTimeDeltaPartialTick(false);
        float share;
        int color;
        if (pressed >= 0 && t > pressed + 2) {
            share = Math.min(1f, (t - pressed) / family.get().hold().get());
            color = share >= 1f ? 0xFFE8B23A : 0xFFE0E0E0;
        } else if (pressed < 0 && t < ready) {
            share = 1f - (ready - t) / Swings.pause(p);
            color = 0xFF808080;
        } else return;
        int w = 18, x = g.guiWidth() / 2 - w / 2, y = g.guiHeight() / 2 + 9;
        g.fill(x - 1, y - 1, x + w + 1, y + 2, 0x80000000);
        g.fill(x, y, x + Math.round(w * Math.clamp(share, 0f, 1f)), y + 1, color);
    }
}
