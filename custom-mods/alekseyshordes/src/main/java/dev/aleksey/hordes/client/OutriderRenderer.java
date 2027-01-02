package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.hotzone.arena.OutriderEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** The miniboss: the steed's model and animations, bigger and in its own colors (scripts/gen-placeholder-textures.py). */
public class OutriderRenderer extends GeoEntityRenderer<OutriderEntity> {
    public OutriderRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<OutriderEntity>(AlekseysHordes.id("blighted_steed"), true).withAltTexture(AlekseysHordes.id("outrider")));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        withScale(1.2f);
        shadowRadius = 1.3f;
    }

    @Override
    protected float getDeathMaxRotation(OutriderEntity entity) { return 0; }
}
