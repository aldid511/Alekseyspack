package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Damage matrix for zombies by source. Explosions hurt light zombies most, fire hurts everything except brutes,
 * and player bullets hurt heavies and brutes least. Zombie class comes from its military armor count and kind.
 * Numbers live in {@link GearTuning}. Headshot and AP splits are left to TaCZ's gun data.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class ZombieMatrix {
    private ZombieMatrix() {}

    public static final int UNARMORED = 0, ARMORED = 1, HEAVY = 2, BRUTE = 3;

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Zombie z) || z.level().isClientSide()) return;
        var source = event.getSource();
        double mult;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            mult = GearTuning.MATRIX_EXPLOSION[zombieClass(z)];
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            mult = GearTuning.MATRIX_FIRE[zombieClass(z)];
        } else if (source.getEntity() instanceof Player && source.getDirectEntity() != source.getEntity()) {
            mult = GearTuning.MATRIX_BULLET[zombieClass(z)];
        } else {
            return;
        }
        event.setAmount((float) (event.getAmount() * mult));
        // Brutes hit by an explosion (RPG, grenade) are crippled: slowed for a while.
        if (source.is(DamageTypeTags.IS_EXPLOSION) && zombieClass(z) == BRUTE && z.level() instanceof ServerLevel) {
            z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, GearTuning.BRUTE_CRIPPLE_TICKS, GearTuning.BRUTE_CRIPPLE_LEVEL));
        }
    }

    /** Zombie class: Blighted brutes and juggernauts are BRUTE; 3-4 military pieces or a captain are HEAVY; 1-2 pieces a regular brute or an armored kind are ARMORED. */
    public static int zombieClass(Zombie z) {
        BlightedKind kind = z instanceof BlightedZombie bz ? bz.kind() : null;
        if (kind == BlightedKind.BRUTE || kind == BlightedKind.JUGGERNAUT) return BRUTE;
        int pieces = GearDamage.militaryPieces(z);
        if (kind == BlightedKind.CAPTAIN || pieces >= 3) return HEAVY;
        if (kind == BlightedKind.ARMORED || kind == BlightedKind.REGULAR_BRUTE || pieces >= 1) return ARMORED;
        return UNARMORED;
    }
}
