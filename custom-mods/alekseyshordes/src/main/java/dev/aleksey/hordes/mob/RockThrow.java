package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * No zombies with fishing rods: one that is given a rod (Enhanced AI does that) loses it and throws slow rocks
 * instead. The rock is a snowball that looks like cobblestone and hurts.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class RockThrow {
    private static final String THROWER = "ah_rock_thrower";
    private static final String ROCK = "ah_rock";
    private static final double MIN = 5, MAX = 18;
    private static final float SPEED = 0.75f, DAMAGE = 3f;
    /** Ticks between throws, checked once a second. */
    private static final int COOLDOWN = 80;

    private RockThrow() {}

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Zombie zombie) || zombie.level().isClientSide
                || (zombie.tickCount + zombie.getId()) % 20 != 0 || !zombie.isAlive()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            if (zombie.getItemInHand(hand).is(Items.FISHING_ROD)) {
                zombie.setItemInHand(hand, ItemStack.EMPTY);
                zombie.addTag(THROWER);
            }
        }
        if (!zombie.getTags().contains(THROWER)) return;
        LivingEntity target = zombie.getTarget();
        if (!(target instanceof Player) || !target.isAlive()) return;
        long now = zombie.level().getGameTime();
        double d = zombie.distanceTo(target);
        if (d < MIN || d > MAX || now < zombie.getPersistentData().getLong(ROCK) || !zombie.hasLineOfSight(target)) return;
        zombie.getPersistentData().putLong(ROCK, now + COOLDOWN);

        Snowball rock = new Snowball(zombie.level(), zombie);
        rock.setItem(new ItemStack(Items.COBBLESTONE));
        rock.addTag(ROCK);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(rock.position());
        double flight = aim.horizontalDistance() / SPEED;
        // Aim above the target by about what gravity pulls it down on the way.
        rock.shoot(aim.x, aim.y + 0.017 * flight * flight, aim.z, SPEED, 3f);
        zombie.swing(InteractionHand.MAIN_HAND);
        zombie.playSound(SoundEvents.SNOWBALL_THROW, 1f, 0.5f);
        zombie.level().addFreshEntity(rock);
    }

    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof Snowball rock) || rock.level().isClientSide
                || !rock.getTags().contains(ROCK) || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        if (hit.getEntity() instanceof Monster) {
            event.setCanceled(true); // flies past other zombies
        } else {
            hit.getEntity().hurt(rock.damageSources().mobProjectile(rock,
                    rock.getOwner() instanceof LivingEntity owner ? owner : null), DAMAGE);
        }
    }
}
