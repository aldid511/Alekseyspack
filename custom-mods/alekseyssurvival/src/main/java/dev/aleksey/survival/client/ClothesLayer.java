package dev.aleksey.survival.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Wear;
import dev.aleksey.survival.gear.WearItem;
import dev.aleksey.survival.gear.Worn;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What a player wears, drawn over the body: one picture per piece (textures/clothes/&lt;id&gt;.png, laid out like a skin with
 * both arms and legs from the right one), so another look is another picture. Backpacks have a shape (Packs).
 */
public final class ClothesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** How far each place stands off the body, so what goes over the other also shows over it. */
    private static final Map<Place, Float> OFF = Map.of(Place.PANTS, 0.29f, Place.SHOES, 0.36f, Place.TOP, 0.33f, Place.GLOVES, 0.38f, Place.BODY, 0.55f, Place.HEAD, 0.6f);
    static final Place[] ORDER = {Place.PANTS, Place.SHOES, Place.TOP, Place.GLOVES, Place.BODY, Place.HEAD};

    private final Map<Place, HumanoidModel<AbstractClientPlayer>> models = new EnumMap<>(Place.class);
    private final Packs packs;

    public ClothesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet baked) {
        super(parent);
        for (Place place : ORDER) models.put(place, new HumanoidModel<>(baked.bakeLayer(id(place))));
        packs = new Packs(baked);
    }

    static ModelLayerLocation id(Place place) { return new ModelLayerLocation(AlekseysSurvival.id("clothes"), place.id()); }

    static void definitions(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Place place : ORDER) event.registerLayerDefinition(id(place), () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(OFF.get(place)), 0f), 64, 64));
        Packs.definitions(event);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float swing, float swingAmount, float partial, float age, float yaw, float pitch) {
        if (p.isInvisible()) return;
        for (Place place : ORDER) {
            Wear wear = wear(p, place);
            if (wear == null) continue;
            HumanoidModel<AbstractClientPlayer> model = models.get(place);
            getParentModel().copyPropertiesTo(model);
            model.setAllVisible(false);
            switch (place) {
                case HEAD -> model.head.visible = true;
                case GLOVES -> model.leftArm.visible = model.rightArm.visible = true;
                case TOP -> model.body.visible = model.leftArm.visible = model.rightArm.visible = true;
                case BODY -> {
                    model.body.visible = true;
                    model.leftArm.visible = model.rightArm.visible = wear.coversArms();
                    model.leftLeg.visible = model.rightLeg.visible = wear.coversLegs();
                }
                default -> model.leftLeg.visible = model.rightLeg.visible = true;
            }
            var texture = AlekseysSurvival.id("textures/clothes/" + wear.id + ".png");
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
        }
        Wear pack = wear(p, Place.BACK);
        if (pack == null) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        packs.render(pack, pose, buffers, light);
        pose.popPose();
    }

    private static Wear wear(Player p, Place place) {
        ItemStack stack = Worn.get(p, place);
        return stack.getItem() instanceof WearItem w ? w.wear : null;
    }
}
