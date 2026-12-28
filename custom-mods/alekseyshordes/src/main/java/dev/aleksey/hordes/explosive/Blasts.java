package dev.aleksey.hordes.explosive;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The bang itself: sound, smoke, noise and (if set) broken blocks. Who gets hurt is up to the caller. */
final class Blasts {
    private Blasts() {}

    static void bang(ServerLevel level, Entity source, DamageSource damage, Vec3 at, float power, boolean breaks, boolean hurtsPlayers) {
        // A real explosion, so that everything that listens for one (zombie hearing) still does.
        level.explode(source, damage, new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return false;
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return !hurtsPlayers && entity instanceof Player ? 0 : 1;
            }
        }, at.x, at.y, at.z, power, false, breaks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
    }
}
