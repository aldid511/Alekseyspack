package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BreachEvents {
    /** Mobs that path to and break into bases. Entity type tag alekseyshordes:breachers. */
    public static final TagKey<EntityType<?>> BREACHERS = TagKey.create(Registries.ENTITY_TYPE, AlekseysHordes.id("breachers"));
    /** Goal priority: after melee attack (2), before wandering (5+). */
    private static final int PRIORITY = 4;

    private BreachEvents() {}

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof PathfinderMob mob && mob.getType().is(BREACHERS)) {
            mob.goalSelector.addGoal(PRIORITY, new BreachGoal(mob));
        }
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
