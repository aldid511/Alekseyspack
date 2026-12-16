package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.breach.BlockDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A cement pallet (or a torn-off concrete chunk) thrown by the Gravewarden. Flies in an arc,
 * bursts on impact: direct and splash damage, block damage in a 3x3x3 area, and a dust cloud
 * that fills the boss floor and the floors above and below.
 */
public class CementPalletEntity extends ThrowableProjectile {
    public static final float DIRECT_DAMAGE = 18f, SPLASH_DAMAGE = 8f, SPLASH_RADIUS = 3f;
    private static final float BLOCK_DAMAGE_CENTER = 500f, BLOCK_DAMAGE_EDGE = 250f;
    public static final double GRAVITY = 0.05;

    /** 1 = cement pallet, 2 = concrete chunk torn off a wall or pillar. */
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(CementPalletEntity.class, EntityDataSerializers.BYTE);

    public CementPalletEntity(EntityType<? extends CementPalletEntity> type, Level level) {
        super(type, level);
    }

    public CementPalletEntity(Level level, LivingEntity thrower, byte kind) {
        super(ModEntities.CEMENT_PALLET.get(), thrower, level);
        entityData.set(KIND, kind);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 1);
    }

    public byte kind() {
        return entityData.get(KIND);
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !(e instanceof Enemy);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > 200) discard();
        if (level().isClientSide()) {
            level().addParticle(ParticleTypes.WHITE_ASH, getX(), getY() + 0.5, getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel level && !isRemoved()) {
            Entity direct = result instanceof EntityHitResult ehr ? ehr.getEntity() : null;
            burst(level, result.getLocation(), direct);
            discard();
        }
    }

    private void burst(ServerLevel level, Vec3 at, Entity directHit) {
        LivingEntity thrower = getOwner() instanceof LivingEntity le ? le : null;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.7f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 2.0f, 0.6f);
        BlockState dustState = kind() == 2 ? Blocks.GRAY_CONCRETE.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dustState), at.x, at.y + 0.5, at.z, 120, 1.5, 1.0, 1.5, 0.3);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 2, 0.6, 0.4, 0.6, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.5, at.z, 30, 2.0, 1.0, 2.0, 0.02);

        var src = damageSources().mobProjectile(this, thrower);
        if (directHit instanceof LivingEntity le) le.hurt(src, DIRECT_DAMAGE);
        AABB box = new AABB(at, at).inflate(SPLASH_RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != directHit && e != thrower && !(e instanceof Enemy))) {
            if (e.position().distanceTo(at) > SPLASH_RADIUS + 0.5) continue;
            if (e.hurt(src, SPLASH_DAMAGE)) {
                Vec3 push = e.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.6);
                e.push(push.x, 0.35, push.z);
                e.hurtMarked = true;
            }
        }

        BlockPos center = BlockPos.containing(at);
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos p = center.offset(dx, dy, dz);
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.is(Blocks.REINFORCED_DEEPSLATE)) continue;
            boolean core = dx == 0 && dy == 0 && dz == 0;
            BlockDamage.hit(level, p, core ? BLOCK_DAMAGE_CENTER : BLOCK_DAMAGE_EDGE);
        }

        if (thrower instanceof GravewardenEntity gw) gw.addDust();
    }
}
