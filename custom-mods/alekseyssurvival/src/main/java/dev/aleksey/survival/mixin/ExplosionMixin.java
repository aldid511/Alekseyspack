package dev.aleksey.survival.mixin;

import dev.aleksey.survival.SurvivalConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Explosions leave no blocks lying around as items, so a missile on a city doesn't bury the game in them. */
@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Redirect(method = "finalizeExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V"))
    private void as$noDrops(Level level, BlockPos pos, ItemStack stack) {
        if (!SurvivalConfig.BLASTS_DROP_NOTHING.get()) Block.popResource(level, pos, stack);
    }
}
