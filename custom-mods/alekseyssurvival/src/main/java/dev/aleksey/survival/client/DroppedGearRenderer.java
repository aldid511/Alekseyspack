package dev.aleksey.survival.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Wear;
import dev.aleksey.survival.gear.WearItem;
import dev.aleksey.survival.world.DroppedGear;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Clothes laid out flat on the ground, as large as on a player; backpacks as they are, turned by how far they rolled. */
final class DroppedGearRenderer extends EntityRenderer<DroppedGear> {
    private final Map<Place, HumanoidModel<LivingEntity>> models = new EnumMap<>(Place.class);
    private final Packs packs;
    private final ItemRenderer items;

    DroppedGearRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        items = ctx.getItemRenderer();
        packs = new Packs(ctx.getModelSet());
        for (Place place : ClothesLayer.ORDER) {
            HumanoidModel<LivingEntity> m = new HumanoidModel<>(ctx.bakeLayer(ClothesLayer.id(place)));
            m.setAllVisible(false);
            switch (place) {
                case HEAD -> m.head.visible = true;
                case GLOVES -> m.leftArm.visible = m.rightArm.visible = true;
                case TOP -> m.body.visible = m.leftArm.visible = m.rightArm.visible = true;
                case BODY -> m.body.visible = true;
                default -> m.leftLeg.visible = m.rightLeg.visible = true;
            }
            // laid out by hand: sleeves and legs a little apart, gloves and shoes side by side
            switch (place) {
                case TOP -> spread(m.rightArm, m.leftArm, 0.3f);
                case BODY -> {
                    spread(m.rightArm, m.leftArm, 0.3f);
                    spread(m.rightLeg, m.leftLeg, 0.08f);
                }
                case PANTS -> spread(m.rightLeg, m.leftLeg, 0.08f);
                case GLOVES -> {
                    m.rightArm.x = -2.4f;
                    m.leftArm.x = 2.4f;
                    spread(m.rightArm, m.leftArm, 0.12f);
                }
                case SHOES -> spread(m.rightLeg, m.leftLeg, 0.02f);
                default -> {}
            }
            models.put(place, m);
        }
    }

    private static void spread(net.minecraft.client.model.geom.ModelPart right, net.minecraft.client.model.geom.ModelPart left, float by) {
        right.zRot = by;
        left.zRot = -by;
    }

    @Override
    public void render(DroppedGear gear, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(gear, yaw, partial, pose, buffers, light);
        ItemStack look = gear.look();
        if (look.isEmpty()) return;
        pose.pushPose();
        if (look.getItem() instanceof WearItem w) {
            if (w.wear.place == Place.BACK) pack(gear, w.wear, partial, pose, buffers, light);
            else flat(gear, w.wear, pose, buffers, light);
        } else {
            pose.translate(0, 0.06, 0);
            pose.mulPose(Axis.YP.rotationDegrees(gear.getYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.8f, 0.8f, 1.6f);
            items.renderStatic(look, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, gear.level(), gear.getId());
        }
        pose.popPose();
    }

    private void pack(DroppedGear gear, Wear wear, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float roll = Mth.lerp(partial, gear.rollBefore, gear.roll);
        double a = Math.toRadians(roll);
        float half = packs.halfHeight(wear), deep = packs.halfDepth(wear);
        pose.translate(0, Math.abs(Math.cos(a)) * half + Math.abs(Math.sin(a)) * deep, 0);
        // tumbles the way it goes, and faces somewhere of its own
        pose.mulPose(Axis.YP.rotationDegrees(gear.heading));
        pose.mulPose(Axis.XP.rotationDegrees(roll));
        pose.scale(-1, -1, 1);
        packs.center(wear, pose);
        packs.render(wear, pose, buffers, light);
    }

    private void flat(DroppedGear gear, Wear wear, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.mulPose(Axis.YP.rotationDegrees(gear.getYRot()));
        float size = 0.9375f;
        switch (wear.place) {
            case HEAD -> {
                // upright, its rim on the ground
                pose.scale(size, size * 0.75f, size);
                pose.translate(0, -4 / 16f, 0);
            }
            case SHOES -> {
                pose.scale(size, size, size);
                pose.translate(0, 1.53f, 0); // the soles just above the ground
            }
            default -> {
                float middle = wear.place == Place.PANTS ? 18 : wear.place == Place.GLOVES ? 10 : 6;
                pose.translate(0, 0.045, 0);
                pose.scale(size, 0.28f, size);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.translate(0, middle / 16f, 0);
            }
        }
        pose.scale(-1, -1, 1);
        HumanoidModel<LivingEntity> model = models.get(wear.place);
        if (wear.place == Place.BODY) {
            model.leftArm.visible = model.rightArm.visible = wear.coversArms();
            model.leftLeg.visible = model.rightLeg.visible = wear.coversLegs();
        }
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(AlekseysSurvival.id("textures/clothes/" + wear.id + ".png"))), light, OverlayTexture.NO_OVERLAY);
    }

    @Override
    public ResourceLocation getTextureLocation(DroppedGear gear) { return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS; }
}
