package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.mob.GravewardenEntity;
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

    /** The death animation handles the fall; don't tip the model over like vanilla mobs. */
    @Override
    protected float getDeathMaxRotation(GravewardenEntity entity) {
        return 0;
    }
}
