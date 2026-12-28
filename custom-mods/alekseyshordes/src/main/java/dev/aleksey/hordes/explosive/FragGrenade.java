package dev.aleksey.hordes.explosive;

import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.mob.Lure;
import dev.aleksey.hordes.sleep.Sleepers;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A thrown frag: bounces, rolls to a stop and goes off 2.5 seconds after the throw. Much louder than a gunshot. */
public class FragGrenade extends ThrowableItemProjectile {
    private static final int FUSE = 50;
    private static final double FULL_RADIUS = 3, RADIUS = 7;
    private static final float FULL_DAMAGE = 45, EDGE_DAMAGE = 8;

    private int fuse = FUSE;

    public FragGrenade(EntityType<? extends FragGrenade> type, Level level) {
        super(type, level);
    }

    public FragGrenade(Level level, LivingEntity thrower) {
        super(ModEntities.FRAG_GRENADE.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModRegistry.FRAG_GRENADE.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && !isRemoved() && --fuse <= 0) detonate(level);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        Vec3 v = getDeltaMovement();
        Direction.Axis axis = hit.getDirection().getAxis();
        double x = v.x * (axis == Direction.Axis.X ? -0.4 : 0.7);
        double y = v.y * (axis == Direction.Axis.Y ? -0.3 : 0.7);
        double z = v.z * (axis == Direction.Axis.Z ? -0.4 : 0.7);
        if (axis == Direction.Axis.Y && Math.abs(y) < 0.08) y = 0;
        else if (v.lengthSqr() > 0.04) playSound(SoundEvents.ANVIL_HIT, 0.3f, 1.8f);
        setDeltaMovement(x, y, z);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        setDeltaMovement(getDeltaMovement().scale(-0.15));
    }

    private void detonate(ServerLevel level) {
        discard();
        Vec3 at = position().add(0, 0.15, 0);
        Entity owner = getOwner();
        boolean hurtsPlayers = ExplosivesConfig.GRENADE_HURTS_PLAYERS.get();
        DamageSource source = level.damageSources().explosion(this, owner);
        Blasts.bang(level, this, source, at, 3.0f, ExplosivesConfig.GRENADE_BREAKS_BLOCKS.get(), hurtsPlayers);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RADIUS))) {
            if (!e.isAlive() || e instanceof ArmorStand || e instanceof Player && !hurtsPlayers) continue;
            double d = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
            if (d > RADIUS) continue;
            double damage = d <= FULL_RADIUS ? FULL_DAMAGE : FULL_DAMAGE - (FULL_DAMAGE - EDGE_DAMAGE) * (d - FULL_RADIUS) / (RADIUS - FULL_RADIUS);
            damage *= Explosion.getSeenPercent(at, e); // walls and cover protect
            if (e instanceof Player) damage *= 0.5;
            if (damage > 0) e.hurt(source, (float) damage);
        }
        // Heard far past the ordinary explosion, which the bang above already counts as.
        double range = ExplosivesConfig.GRENADE_NOISE.get() * WorldConfig.GUN_NOISE.get();
        Lure.noise(level, at, range);
        Sleepers.noise(level, at, Sleepers.EXPLOSION_RADIUS * 1.5, owner);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fuse", fuse);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Fuse")) fuse = tag.getInt("Fuse");
    }
}
