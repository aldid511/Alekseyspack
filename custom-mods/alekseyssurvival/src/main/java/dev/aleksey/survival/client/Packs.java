package dev.aleksey.survival.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.Wear;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** The shapes of backpacks, in skin pixels, on the back of the body part. Texture 64 x 64: bag at 0 0, front pocket at 0 24, roll on top at 0 44. */
final class Packs {
    private static final List<Wear> PACKS = Wear.all().stream().filter(w -> w.shape != null).toList();

    private final Map<Wear, ModelPart> parts = new HashMap<>();

    Packs(EntityModelSet baked) { PACKS.forEach(w -> parts.put(w, baked.bakeLayer(id(w)))); }

    private static ModelLayerLocation id(Wear w) { return new ModelLayerLocation(AlekseysSurvival.id("pack"), w.id); }

    static void definitions(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
        PACKS.forEach(wear -> event.registerLayerDefinition(id(wear), () -> {
            Wear.Shape s = wear.shape;
            MeshDefinition mesh = new MeshDefinition();
            float back = 2.6f;
            CubeListBuilder cubes = CubeListBuilder.create().texOffs(0, 0).addBox(-s.w() / 2f, s.top(), back, s.w(), s.h(), s.d())
                    .texOffs(0, 24).addBox(-s.w() / 2f + 1, s.top() + s.h() / 2f, back + s.d(), s.w() - 2, s.h() / 2 - 1, 2);
            if (s.roll()) cubes.texOffs(0, 44).addBox(-s.w() / 2f - 1, s.top() - 3, back + 1, s.w() + 2, 3, 3);
            mesh.getRoot().addOrReplaceChild("pack", cubes, PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64);
        }));
    }

    float halfHeight(Wear wear) { return wear.shape.h() / 32f; }
    float halfDepth(Wear wear) { return wear.shape.d() / 32f; }

    /** Moves the middle of the bag to where the pose is, instead of the shoulders of who wears it. */
    void center(Wear wear, PoseStack pose) {
        Wear.Shape s = wear.shape;
        pose.translate(0, -(s.top() + s.h() / 2f) / 16f, -(2.6f + s.d() / 2f) / 16f);
    }

    void render(Wear wear, PoseStack pose, MultiBufferSource buffers, int light) {
        ModelPart part = parts.get(wear);
        if (part == null) return;
        var texture = AlekseysSurvival.id("textures/clothes/" + wear.id + ".png");
        part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
    }
}
