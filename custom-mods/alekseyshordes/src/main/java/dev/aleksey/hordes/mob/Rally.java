package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Screamer rally: while a screamer is alive, its scream calls every zombie within {@link #RANGE} blocks (regular
 * ones and horde ones, not sleeping den mobs) to walk to it. Once a mob is within {@link #DONE} blocks, or the
 * screamer dies, or a minute passes without a new scream, the rally ends for that mob and its own AI takes over.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Rally {
    public static final double RANGE = 160, DONE = 12;
    private static final ResourceLocation FOLLOW = AlekseysHordes.id("rally_follow");
    private static final long DURATION = 1200;

    private record Rec(UUID screamer, long until) {}

    private static final Map<UUID, Rec> RALLIED = new HashMap<>();

    private Rally() {}

    /** Called when the screamer's scream lands. */
    public static void call(ServerLevel level, BlightedZombie screamer) {
        long until = level.getGameTime() + DURATION;
        var box = screamer.getBoundingBox().inflate(RANGE, 64, RANGE);
        for (Zombie m : level.getEntitiesOfClass(Zombie.class, box)) {
            if (m == screamer || !m.isAlive()) continue;
            if (m.getTags().contains("den_asleep")) continue;
            // Busy mobs are not interrupted: ones that already have a target, and horde-night mobs (their target is the Home Block).
            if (m.getTarget() != null || m.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG)) continue;
            AttributeInstance fr = m.getAttribute(Attributes.FOLLOW_RANGE);
            if (fr != null && !fr.hasModifier(FOLLOW)) {
                fr.addTransientModifier(new AttributeModifier(FOLLOW, RANGE + 40, AttributeModifier.Operation.ADD_VALUE));
            }
            RALLIED.put(m.getUUID(), new Rec(screamer.getUUID(), until));
        }
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 7 || RALLIED.isEmpty()) return;
        int moved = 0;
        Iterator<Map.Entry<UUID, Rec>> it = RALLIED.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Entity ent = level.getEntity(e.getKey());
            if (ent == null) continue; // another dimension or unloaded: keep until it expires below
            Entity sc = level.getEntity(e.getValue().screamer());
            if (!(ent instanceof Mob mob) || !mob.isAlive() || mob.getTarget() != null || sc == null || !sc.isAlive() || level.getGameTime() > e.getValue().until()
                    || mob.distanceToSqr(sc) < DONE * DONE) {
                release(ent);
                it.remove();
                continue;
            }
            if (moved < 40) {
                moved++;
                mob.getNavigation().moveTo(sc.getX(), sc.getY(), sc.getZ(), 1.0);
            }
        }
    }

    private static void release(Entity ent) {
        if (ent instanceof Mob mob) {
            AttributeInstance fr = mob.getAttribute(Attributes.FOLLOW_RANGE);
            if (fr != null && fr.hasModifier(FOLLOW)) fr.removeModifier(FOLLOW);
        }
    }
}
