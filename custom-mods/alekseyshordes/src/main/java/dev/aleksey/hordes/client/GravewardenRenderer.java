package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aleksey.hordes.mob.GravewardenEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Model, animations and textures live in assets/alekseyshordes/{geo,animations,textures}/entity/gravewarden. */
public class GravewardenRenderer extends GeoEntityRenderer<GravewardenEntity> {
    public GravewardenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<>(AlekseysHordes.id("gravewarden")));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 1.4f;
    }

    /** The pallet (or concrete chunk) he holds overhead. */
    @Override
    public void render(GravewardenEntity entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, entityYaw, partialTick, pose, buffers, light);
        byte held = entity.held();
        if (held == GravewardenEntity.HELD_NONE || entity.isDeadOrDying()) return;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot)));
        pose.translate(0, 4.35, 0.15);
        PalletRender.render(pose, buffers, light, 0.7f, held);
        pose.popPose();
    }

    /** The death animation handles the fall; don't tip the model over like vanilla mobs. */
    @Override
    protected float getDeathMaxRotation(GravewardenEntity entity) {
        return 0;
    }
}
