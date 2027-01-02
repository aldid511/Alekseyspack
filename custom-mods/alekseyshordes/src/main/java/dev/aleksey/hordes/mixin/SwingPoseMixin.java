package dev.aleksey.hordes.mixin;

import dev.aleksey.hordes.melee.client.SwingAnim;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players' arms follow their melee swing (melee/client/SwingAnim). Sleeves and armor copy the arms afterwards. */
@Mixin(HumanoidModel.class)
public abstract class SwingPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ah$swing(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof Player player) SwingAnim.pose(player, (HumanoidModel<?>) (Object) this);
    }
}
