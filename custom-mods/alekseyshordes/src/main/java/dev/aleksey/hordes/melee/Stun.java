package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.gear.ZombieMatrix;
import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.GravewardenEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.Tags;

/** A blow that leaves a mob standing there for a moment: no steps, no attacks, and the attack it had begun is lost. */
public final class Stun {
    /** On every mob (mixin/StunMixin): the game time its stun ends, and until when it can't be stunned again. */
    public interface Stunned {
        long ah$stunEnd();
        long ah$stunSafe();
        void ah$stun(long end, long safe);
    }

    private Stun() {}

    public static boolean stunned(Mob mob) { return ((Stunned) mob).ah$stunEnd() > mob.level().getGameTime(); }

    /** Ticks the mob is stunned for, 0 if it shrugs it off. */
    public static int apply(LivingEntity target, int ticks, boolean held) {
        if (ticks <= 0 || !(target instanceof Mob mob) || !(mob instanceof Enemy) || !mob.isAlive() || !(mob.level() instanceof ServerLevel level)) return 0;
        if (mob instanceof GravewardenEntity || mob.getType().is(Tags.EntityTypes.BOSSES)) return 0;
        if (mob instanceof BlightedZombie b && b.kind() == BlightedKind.JUGGERNAUT) return 0;
        if (mob instanceof Zombie z && ZombieMatrix.zombieClass(z) == ZombieMatrix.BRUTE || mob instanceof BlightedZombie b && b.kind().brute()) {
            if (!held) return 0;
            ticks = (int) Math.round(ticks * MeleeConfig.TOUGH_STUN.get());
        }
        long now = level.getGameTime();
        if (ticks <= 0 || ((Stunned) mob).ah$stunSafe() > now) return 0;
        ((Stunned) mob).ah$stun(now + ticks, now + ticks + MeleeConfig.STUN_BREAK.get());
        mob.getNavigation().stop();
        if (mob instanceof BlightedZombie b) b.interrupt();
        level.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(), 6 + ticks / 4, 0.25, 0.1, 0.25, 0.15);
        return ticks;
    }
}
