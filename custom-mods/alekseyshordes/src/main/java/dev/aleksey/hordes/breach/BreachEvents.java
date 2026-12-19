package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BreachEvents {
    /** Mobs that path to and break into bases. Entity type tag alekseyshordes:breachers. */
    public static final TagKey<EntityType<?>> BREACHERS = TagKey.create(Registries.ENTITY_TYPE, AlekseysHordes.id("breachers"));
    /** Breachers that climb walls instead of pathing around them (spiders). */
    public static final TagKey<EntityType<?>> CLIMBERS = TagKey.create(Registries.ENTITY_TYPE, AlekseysHordes.id("climbers"));
    /** Turret entities that mounted skeletons shoot. Anything whose class name says "Turret" counts too. */
    public static final TagKey<EntityType<?>> TURRETS = TagKey.create(Registries.ENTITY_TYPE, AlekseysHordes.id("turrets"));
    /** Goal priority: after melee attack (2), before wandering (5+). */
    private static final int PRIORITY = 4;

    private BreachEvents() {}

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof PathfinderMob mob && mob.getType().is(BREACHERS) && !FarmMobs.isFarmMob(mob)) {
            mob.goalSelector.addGoal(PRIORITY, new BreachGoal(mob));
            mob.goalSelector.addGoal(PRIORITY + 1, new InfrastructureGoal(mob));
        }
        // Skeleton horsemen: shoot turrets when no player is a target. Foot skeletons only shoot players.
        if (event.getEntity() instanceof AbstractSkeleton skeleton) {
            skeleton.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(skeleton, LivingEntity.class, 10, true, false,
                    e -> skeleton.isPassenger() && isTurret(e)));
        }
    }

    public static boolean isTurret(LivingEntity e) {
        return e.getType().is(TURRETS) || e.getClass().getSimpleName().toLowerCase().contains("turret");
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Pre event) {
        BreachBudget.reset();
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(BlockHealth.INSTANCE);
    }
}
