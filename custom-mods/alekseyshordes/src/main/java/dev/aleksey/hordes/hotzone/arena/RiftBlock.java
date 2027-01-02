package dev.aleksey.hordes.hotzone.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The glowing inside of a portal: the way into an arena, and back out once its miniboss is dead. {@link Arenas} does the rest. */
public class RiftBlock extends HalfTransparentBlock {
    public RiftBlock(Properties props) { super(props); }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof ServerPlayer p) Arenas.inRift(p);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rnd) {
        if (rnd.nextInt(3) == 0) level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + rnd.nextDouble(), pos.getY() + rnd.nextDouble(), pos.getZ() + rnd.nextDouble(),
                (rnd.nextDouble() - 0.5) * 0.1, 0.02, (rnd.nextDouble() - 0.5) * 0.1);
    }
}
