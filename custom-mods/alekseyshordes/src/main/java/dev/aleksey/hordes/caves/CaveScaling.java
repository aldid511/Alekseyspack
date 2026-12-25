package dev.aleksey.hordes.caves;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Caves get harder with depth AND horde night: hostile mobs that spawn underground (no sky, below y 48) in the overworld get
 * extra health and damage. Factor = 1 + (night - 1) * 0.15 * (0.4 + depth), depth 0 at y 48 to 1 at y -60. Damage
 * share is half of the health bonus and capped at +60%. Skips spawners and spawn eggs (mob farms) and horde mobs.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class CaveScaling {
    private static final ResourceLocation HP = AlekseysHordes.id("cave_hp");
    private static final ResourceLocation DMG = AlekseysHordes.id("cave_dmg");

    /** How deep (blocks) a position is below the natural terrain surface; works on superflat and normal worlds. */
    public static final int MIN_BELOW = 8;

    public static int blocksBelowSurface(ServerLevel level, net.minecraft.core.BlockPos pos) {
        int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ());
        return surface - pos.getY();
    }

    private CaveScaling() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (!(mob instanceof Monster) || mob instanceof BlightedZombie) return;
        MobSpawnType type = event.getSpawnType();
        if (type == MobSpawnType.SPAWNER || type == MobSpawnType.TRIAL_SPAWNER || type == MobSpawnType.SPAWN_EGG
                || type == MobSpawnType.COMMAND) return;
        // During world generation (structure mobs) the level is a WorldGenRegion. Asking the ServerLevel for a height there
        // waits on the chunk that is still being generated and freezes the server.
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        int y = (int) Math.floor(event.getY());
        int below = blocksBelowSurface(level, mob.blockPosition());
        if (below < MIN_BELOW || level.canSeeSky(mob.blockPosition())) return;
        int night = dev.aleksey.hordes.director.NightPlan.nightNumber(HordeState.get(level.getServer()).week);
        if (night <= 1) return;
        double depth = Math.min(1.0, below / 100.0);
        double bonus = (night - 1) * 0.15 * (0.4 + depth);
        add(mob.getAttribute(Attributes.MAX_HEALTH), HP, bonus);
        add(mob.getAttribute(Attributes.ATTACK_DAMAGE), DMG, Math.min(0.6, bonus * 0.5));
        mob.setHealth(mob.getMaxHealth());
    }

    private static void add(AttributeInstance inst, ResourceLocation id, double value) {
        if (inst != null && value > 0 && inst.getModifier(id) == null) {
            inst.addPermanentModifier(new AttributeModifier(id, value, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
