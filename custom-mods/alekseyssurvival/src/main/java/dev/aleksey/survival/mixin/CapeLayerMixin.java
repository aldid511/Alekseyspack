package dev.aleksey.survival.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No cape through a backpack. */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void as$pack(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        if (!Worn.get(p, Place.BACK).isEmpty()) ci.cancel();
    }
}
