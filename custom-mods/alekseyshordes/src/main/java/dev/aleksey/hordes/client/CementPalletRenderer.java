package dev.aleksey.hordes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.hordes.mob.CementPalletEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** A tumbling cement pallet in flight. */
public class CementPalletRenderer extends EntityRenderer<CementPalletEntity> {
    public CementPalletRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.6f;
    }

    @Override
    public void render(CementPalletEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float t = e.tickCount + partialTick;
        pose.translate(0, 0.6, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(t * 14f));
        pose.translate(0, -0.6, 0);
        PalletRender.render(pose, buffers, light, 0.6f, e.kind());
        pose.popPose();
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CementPalletEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
