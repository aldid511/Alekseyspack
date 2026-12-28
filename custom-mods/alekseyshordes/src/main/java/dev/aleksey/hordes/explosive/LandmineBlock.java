package dev.aleksey.hordes.explosive;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.mob.GravewardenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A pressure mine. Nothing collides with it, so zombies neither hit nor break it. It arms itself a moment after
 * being set down and goes off under the first hostile mob: everything on its block and the four beside it dies,
 * the rest within two blocks is hurt. Players never set it off.
 */
public class LandmineBlock extends Block {
    public static final MapCodec<LandmineBlock> CODEC = simpleCodec(LandmineBlock::new);
    public static final BooleanProperty ARMED = BlockStateProperties.POWERED;
    /** 1.25 seconds. */
    public static final int ARM_TICKS = 25;
    private static final float KILL = 10_000f, SPLASH = 12f;
    private static final double SPLASH_RADIUS = 2.5;
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 2, 13);

    public LandmineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ARMED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ARMED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportRigidBlock(level, pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!state.getValue(ARMED) && !old.is(this)) level.scheduleTick(pos, this, ARM_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(ARMED)) return;
        level.setBlock(pos, state.setValue(ARMED, true), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 1.6f);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel server) || !state.getValue(ARMED)) return;
        if (entity instanceof Enemy && entity.isAlive() && entity.getY() < pos.getY() + 0.5) detonate(server, pos);
    }

    static void detonate(ServerLevel level, BlockPos pos) {
        level.removeBlock(pos, false);
        Vec3 at = Vec3.atBottomCenterOf(pos).add(0, 0.2, 0);
        boolean hurtsPlayers = ExplosivesConfig.MINE_HURTS_PLAYERS.get();
        DamageSource source = level.damageSources().explosion((Entity) null, null);
        Blasts.bang(level, null, source, at, 2.0f, ExplosivesConfig.MINE_BREAKS_BLOCKS.get(), hurtsPlayers);
        AABB area = new AABB(pos).inflate(SPLASH_RADIUS, 1.5, SPLASH_RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (!e.isAlive() || e instanceof ArmorStand || e instanceof Player && !hurtsPlayers) continue;
            if (inKillZone(pos, e)) {
                boolean boss = e instanceof GravewardenEntity || e.getType().is(Tags.EntityTypes.BOSSES);
                e.hurt(source, boss ? ExplosivesConfig.BOSS_MINE_DAMAGE.get().floatValue() : KILL);
            } else {
                double dx = e.getX() - at.x, dz = e.getZ() - at.z;
                if (dx * dx + dz * dz <= SPLASH_RADIUS * SPLASH_RADIUS && Explosion.getSeenPercent(at, e) > 0) e.hurt(source, SPLASH);
            }
        }
    }

    /** Stands on the mine's block or one of the four touching it (a big mob: reaches over the mine itself). */
    private static boolean inKillZone(BlockPos pos, LivingEntity e) {
        BlockPos feet = e.blockPosition();
        if (Math.abs(feet.getY() - pos.getY()) <= 1 && Math.abs(feet.getX() - pos.getX()) + Math.abs(feet.getZ() - pos.getZ()) <= 1) return true;
        return e.getBoundingBox().intersects(new AABB(pos));
    }
}
