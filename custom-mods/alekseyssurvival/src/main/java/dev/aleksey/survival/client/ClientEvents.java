package dev.aleksey.survival.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.bars.Stress;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.WorkBagItem;
import dev.aleksey.survival.inv.OpenSlots;
import dev.aleksey.survival.med.MedItem;
import dev.aleksey.survival.med.MedItems;
import dev.aleksey.survival.med.Treatment;
import dev.aleksey.survival.rest.Seat;
import javax.annotation.Nullable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Keys, camera sway, the heartbeat and the medicine animation. */
public final class ClientEvents {
    private static final KeyMapping SIT = key("sit_down", GLFW.GLFW_KEY_SEMICOLON), HEAL = key("heal", GLFW.GLFW_KEY_X), BODY = key("body", GLFW.GLFW_KEY_K), DROP_PACK = key("drop_pack", GLFW.GLFW_KEY_O);

    private ClientEvents() {}

    private static KeyMapping key(String id, int code) {
        return new KeyMapping("key.alekseyssurvival." + id, InputConstants.Type.KEYSYM, code, "key.categories.alekseyssurvival");
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(SIT);
            event.register(BODY);
            event.register(DROP_PACK);
            event.register(HEAL);
            WorkBagItem.openScreen = () -> Minecraft.getInstance().setScreen(new GearScreen(Minecraft.getInstance().player));
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(AlekseysSurvival.SEAT.get(), NoopRenderer::new);
            event.registerEntityRenderer(dev.aleksey.survival.world.Things.CORPSE.get(), CorpseRenderer::new);
            event.registerEntityRenderer(dev.aleksey.survival.world.Things.GEAR.get(), DroppedGearRenderer::new);
        }

        @SubscribeEvent
        public static void screens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) { event.register(dev.aleksey.survival.world.SearchMenu.TYPE.get(), LootingScreen::new); }

        @SubscribeEvent
        public static void shapes(EntityRenderersEvent.RegisterLayerDefinitions event) { ClothesLayer.definitions(event); }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new ClothesLayer(r, event.getEntityModels()));
        }

        @SubscribeEvent
        public static void animation(RegisterClientExtensionsEvent event) {
            MedItems.MEDS.values().forEach(item -> event.registerItem(ANIMATION, item.get()));
        }
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null) return;
            while (SIT.consumeClick()) PacketDistributor.sendToServer(new Seat.SitDown());
            while (BODY.consumeClick()) if (mc.screen == null && !p.isCreative()) mc.setScreen(new GearScreen(p, true));
            while (HEAL.consumeClick()) PacketDistributor.sendToServer(new Treatment.Request(-1, -1));
            while (DROP_PACK.consumeClick()) PacketDistributor.sendToServer(new GearAction(GearAction.Kind.DROP_PACK, 0, 0, 0, false));
            Daze.tick(mc);
            boolean lying = ClientBody.get("down") > 0 || ClientBody.get("passOut") > 0;
            if (lying != (p.getForcedPose() == Pose.SWIMMING)) p.setForcedPose(lying ? Pose.SWIMMING : null);
            if (ClientBody.get("stress") >= Stress.MORTAL && p.isAlive() && !mc.isPaused() && p.tickCount % 24 == 0) {
                p.playSound(SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1f);
            }
        }

        /** Any step or jump gets you out of a seat, as sneaking does in vanilla. */
        @SubscribeEvent
        public static void input(MovementInputUpdateEvent event) {
            var in = event.getInput();
            if (event.getEntity().getVehicle() instanceof Seat && (in.forwardImpulse != 0 || in.leftImpulse != 0 || in.jumping)) in.shiftKeyDown = true;
        }

        private static float sway, swayTime, swayYaw, swayPitch;
        private static long lastFrame;

        @SubscribeEvent
        public static void camera(ViewportEvent.ComputeCameraAngles event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || mc.getCameraEntity() != p) return;
            drift(mc, p);
            limp(event, p);
            if (ClientBody.get("concussion") > 0) event.setRoll(event.getRoll() + 5f * ClientBody.daze() * Mth.sin(System.currentTimeMillis() % 100000 / 1000f * 1.3f));
        }

        /** Unsteady hands turn the player, not just the picture: shots always go where the crosshair is. */
        private static void drift(Minecraft mc, LocalPlayer p) {
            long now = System.nanoTime();
            float seconds = Math.min(0.1f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            if (mc.screen != null || mc.isPaused()) return;
            sway += (swayDegrees(p) - sway) * Math.min(1f, seconds * 2f);
            if (sway < 0.01f && swayYaw == 0f && swayPitch == 0f) return;
            swayTime += seconds / 0.7f;
            float amount = sway < 0.01f ? 0f : sway;
            float yaw = Mth.sin(swayTime) * amount, pitch = Mth.cos(swayTime * 1.3f) * amount * 0.6f;
            p.setYRot(p.getYRot() + yaw - swayYaw);
            p.setXRot(Mth.clamp(p.getXRot() + pitch - swayPitch, -90f, 90f));
            swayYaw = yaw;
            swayPitch = pitch;
        }

        private static float swayDegrees(LocalPlayer p) {
            if (!ClientBody.on()) return 0f;
            float s = ClientBody.get("stress") >= Stress.PUNISHED ? 0.8f : 0f;
            if (!ClientBody.is("painkiller")) {
                // a pistol is steadier in one good hand than a rifle
                float gun = SurvivalHooks.get().longGun(p.getMainHandItem()) ? 1.3f : SurvivalHooks.get().gun(p.getMainHandItem()) ? 0.6f : 1f;
                s += 2f * gun * ClientBody.arms() + 1.5f * ClientBody.trouble(BodyPart.HEAD) + 0.8f * ClientBody.get("pain") / 100f;
            }
            if (ClientBody.get("concussion") > 0) s += 2.5f * ClientBody.daze();
            return p.hasEffect(AlekseysSurvival.DRUNK) ? s + 2.5f : s;
        }

        /** Every second step sinks toward the bad leg. */
        private static void limp(ViewportEvent.ComputeCameraAngles event, LocalPlayer p) {
            float legs = ClientBody.on() ? ClientBody.legs() : 0f, part = (float) event.getPartialTick();
            if (legs <= 0f) return;
            if (ClientBody.is("painkiller")) legs *= 0.35f;
            boolean left = ClientBody.trouble(BodyPart.LEFT_LEG) >= ClientBody.trouble(BodyPart.RIGHT_LEG);
            float step = Mth.sin(Mth.lerp(part, p.walkDistO, p.walkDist) * Mth.PI), moving = Mth.clamp(Mth.lerp(part, p.oBob, p.bob) * 12f, 0f, 1f);
            float dip = Math.max(0f, step) * moving * legs;
            event.setRoll(event.getRoll() + (left ? -4f : 4f) * dip);
            event.setPitch(event.getPitch() + 1.2f * dip);
        }

        /** A dark, crossed-out cover over every closed slot. In the foreground, as Mekanism and Voltaic paint their slots late. */
        @SubscribeEvent
        public static void closedSlots(ContainerScreenEvent.Render.Foreground event) {
            for (Slot slot : event.getContainerScreen().getMenu().slots) {
                if (!OpenSlots.closed(slot)) continue;
                int x = slot.x, y = slot.y;
                event.getGuiGraphics().fill(x, y, x + 16, y + 16, 0xB0101010);
                for (int i = 4; i < 12; i++) {
                    event.getGuiGraphics().fill(x + i, y + i, x + i + 1, y + i + 1, 0x60FFFFFF);
                    event.getGuiGraphics().fill(x + i, y + 15 - i, x + i + 1, y + 16 - i, 0x60FFFFFF);
                }
            }
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientBody.clear();
            Daze.clear(Minecraft.getInstance());
            sway = swayYaw = swayPitch = 0f;
            Treatment.Show.now = ItemStack.EMPTY;
        }

        /** Medicine from the body tab or the heal key: seen in the hand, though it never leaves the bag. */
        @SubscribeEvent
        public static void hand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
            LocalPlayer p = Minecraft.getInstance().player;
            if (Treatment.Show.now.isEmpty() || p == null) return;
            event.setCanceled(true);
            if (event.getHand() != InteractionHand.MAIN_HAND) return;
            PoseStack pose = event.getPoseStack();
            boolean right = p.getMainArm() == HumanoidArm.RIGHT;
            pose.pushPose();
            rub(pose, right ? 1 : -1, p.tickCount + event.getPartialTick());
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, Treatment.Show.now,
                    right ? net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND, !right,
                    pose, event.getMultiBufferSource(), event.getPackedLight());
            pose.popPose();
        }
    }

    private static void rub(PoseStack pose, int side, float t) {
        float rub = Mth.sin(t * 0.7F);
        // Vanilla's resting hand position, then in toward the chest and down.
        pose.translate(side * 0.56F, -0.52F, -0.72F);
        pose.translate(-side * 0.28F, -0.12F + 0.03F * rub, 0.18F);
        pose.mulPose(Axis.YP.rotationDegrees(side * (35F + 8F * rub)));
        pose.mulPose(Axis.XP.rotationDegrees(-20F + 6F * Mth.cos(t * 0.7F)));
    }

    /** Third person: the arm works on the body (brush pose). First person: the item comes in to the chest and moves back and forth. */
    private static final IClientItemExtensions ANIMATION = new IClientItemExtensions() {
        @Override
        public @Nullable HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            return entity.isUsingItem() && entity.getUsedItemHand() == hand && entity.getUseItemRemainingTicks() > 0 ? HumanoidModel.ArmPose.BRUSH : null;
        }

        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                               float partialTick, float equipProcess, float swingProcess) {
            if (!player.isUsingItem() || player.getUseItem() != stack || !(stack.getItem() instanceof MedItem)) return false;
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;
            rub(pose, side, player.getTicksUsingItem() + partialTick);
            return true;
        }
    };
}
