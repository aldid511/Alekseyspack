package dev.aleksey.survival.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.survival.AlekseysSurvival;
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

        @SubscribeEvent
        public static void sway(ViewportEvent.ComputeCameraAngles event) {
            float amount = swayDegrees();
            if (amount <= 0f) return;
            double t = System.currentTimeMillis() % 1000000 / 700.0;
            event.setYaw(event.getYaw() + (float) Math.sin(t) * amount);
            event.setPitch(event.getPitch() + (float) Math.cos(t * 1.3) * amount * 0.6f);
        }

        /** Piece 2 of the plan adds broken arms, concussion and pain here. */
        private static float swayDegrees() {
            int stress = ClientBody.get("stress");
            float sway = stress >= Stress.PUNISHED ? 1.2f : stress >= Stress.TIRED ? 0.3f : 0f;
            if (!ClientBody.is("painkiller")) {
                if (ClientBody.lost(BodyPart.LEFT_ARM) || ClientBody.lost(BodyPart.RIGHT_ARM)) sway += 1.0f;
                if (ClientBody.lost(BodyPart.HEAD)) sway += 1.2f;
            }
            return sway;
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
