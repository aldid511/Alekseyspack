package dev.aleksey.survival.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.logging.LogUtils;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.world.Corpse;
import dev.aleksey.survival.world.LiesDown;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Draws a body with the model of whoever died. */
final class CorpseRenderer extends EntityRenderer<Corpse> {
    private static final int FALL = 16;

    CorpseRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    /** A dead player: in their skin, and without a name floating over them. */
    private static final class Dead extends RemotePlayer {
        private String wears = "";

        private Dead(ClientLevel level, GameProfile who) {
            super(level, who);
            entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7E);
        }

        private void dress(String ids) {
            if (ids.equals(wears)) return;
            wears = ids;
            String[] id = ids.split(",", -1);
            for (Place place : Place.values()) Worn.setRaw(this, place, place.ordinal() >= id.length || id[place.ordinal()].isEmpty() ? ItemStack.EMPTY
                    : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id[place.ordinal()]))));
        }

        @Override public boolean isInvisibleTo(Player p) { return true; }
    }

    @Override
    public void render(Corpse body, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(body, yaw, partial, pose, buffers, light);
        if (body.needsModel()) body.setModel(make(body));
        LivingEntity mob = body.model();
        if (mob == null) return;
        float turn = body.getYRot();
        mob.setId(body.getId());
        mob.tickCount = body.tickCount;
        mob.setPos(body.position());
        mob.xo = mob.xOld = body.getX();
        mob.yo = mob.yOld = body.getY();
        mob.zo = mob.zOld = body.getZ();
        mob.setYRot(turn);
        mob.yRotO = mob.yBodyRot = mob.yBodyRotO = mob.yHeadRot = mob.yHeadRotO = turn;
        pose.pushPose();
        if (!(mob instanceof LiesDown)) {
            float f = body.lying ? 1 : Mth.sqrt(Math.min(1, (body.tickCount + partial) / FALL));
            if (mob instanceof Dead d) {
                // on the back
                d.dress(body.wears());
                pose.translate(0, 0.16f * f, 0);
                pose.mulPose(Axis.YP.rotationDegrees(180 - turn));
                pose.translate(0, 0, -0.9f * f);
                pose.mulPose(Axis.XP.rotationDegrees(90 * f));
                pose.mulPose(Axis.YP.rotationDegrees(turn - 180));
            } else {
                // as Minecraft does it, but not half in the ground
                pose.translate(0, mob.getBbWidth() * 0.35f * f, 0);
                pose.mulPose(Axis.YP.rotationDegrees(180 - turn));
                pose.mulPose(Axis.ZP.rotationDegrees(90 * f));
                pose.mulPose(Axis.YP.rotationDegrees(turn - 180));
            }
        }
        entityRenderDispatcher.getRenderer(mob).render(mob, turn, partial, pose, buffers, light);
        pose.popPose();
    }

    private static LivingEntity make(Corpse body) {
        try {
            if (body.player() != null) return new Dead((ClientLevel) body.level(), body.player());
            LivingEntity mob = body.makeMob();
            if (mob instanceof LiesDown d) d.lieDown(body.lying);
            return mob;
        } catch (RuntimeException e) {
            LogUtils.getLogger().warn("[alekseyssurvival] no model for a body", e);
            return null;
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Corpse body) { return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS; }
}
