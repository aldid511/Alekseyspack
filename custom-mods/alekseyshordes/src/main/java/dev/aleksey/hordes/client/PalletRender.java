package dev.aleksey.hordes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Draws a cement pallet (2x2 spruce slab, two layers of concrete powder) or a concrete chunk from blocks. */
final class PalletRender {
    private PalletRender() {}

    /** Drawn centred on the current pose origin, bottom at y=0, scaled. kind 2 = concrete chunk. */
    static void render(PoseStack pose, MultiBufferSource buffers, int light, float scale, byte kind) {
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.translate(-1.0, 0, -1.0);
        if (kind == 2) {
            BlockState concrete = Blocks.GRAY_CONCRETE.defaultBlockState();
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) for (int y = 0; y < 2; y++) {
                if (x + y + z == 3) continue; // a broken corner
                block(pose, buffers, light, blocks, concrete, x, y, z);
            }
        } else {
            BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState();
            BlockState powder = Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState();
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                block(pose, buffers, light, blocks, slab, x, 0, z);
                block(pose, buffers, light, blocks, powder, x, 0.5, z);
                block(pose, buffers, light, blocks, powder, x, 1.5, z);
            }
        }
        pose.popPose();
    }

    private static void block(PoseStack pose, MultiBufferSource buffers, int light, BlockRenderDispatcher blocks, BlockState state, double x, double y, double z) {
        pose.pushPose();
        pose.translate(x, y, z);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
