package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BreachEvents;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.repair.RepairKitItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The same rule as {@link TurretWreck} for turrets that are entities in their own mod: a killing blow from the horde
 * switches the turret off (no AI, no damage) until someone uses a repair kit and iron on it.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class TurretEntities {
    private static final String DISABLED = "ah_turret_disabled";
    private static final int IRON = 4;

    private TurretEntities() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob turret) || !(turret.level() instanceof ServerLevel level)
                || !BreachEvents.isTurret(turret) || !(event.getSource().getEntity() instanceof BlightedZombie)) return;
        event.setCanceled(true);
        turret.setHealth(1f);
        turret.setNoAi(true);
        turret.setInvulnerable(true); // zombies move on instead of beating a dead turret
        turret.addTag(DISABLED);
        level.playSound(null, turret.blockPosition(), SoundEvents.IRON_GOLEM_DEATH, turret.getSoundSource(), 1.0f, 0.7f);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, turret.getX(), turret.getY() + 0.7, turret.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getItemStack().getItem() instanceof RepairKitItem)) return;
        if (!(event.getTarget() instanceof LivingEntity living) || !(living instanceof Mob turret) || !turret.getTags().contains(DISABLED)) return;
        var player = event.getEntity();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!player.isCreative()) {
            if (player.getInventory().countItem(Items.IRON_INGOT) < IRON) {
                player.displayClientMessage(Component.translatable("message.alekseyshordes.wreck_cost", IRON).withStyle(ChatFormatting.GRAY), true);
                return;
            }
            player.getInventory().clearOrCountMatchingItems(s -> s.is(Items.IRON_INGOT), IRON, player.inventoryMenu.getCraftSlots());
        }
        turret.removeTag(DISABLED);
        turret.setInvulnerable(false);
        turret.setNoAi(false);
        turret.setHealth(turret.getMaxHealth());
        level.playSound(null, turret.blockPosition(), SoundEvents.ANVIL_USE, turret.getSoundSource(), 0.6f, 1.2f);
    }
}
