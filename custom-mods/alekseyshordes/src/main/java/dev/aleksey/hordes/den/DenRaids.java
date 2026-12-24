package dev.aleksey.hordes.den;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Raiding parties: an uncleared den within {@link #REACH} blocks of a Home Block sends a squad some nights between
 * horde nights, from tier H4 on. The closer the den, the more often and the bigger. They march and breach like horde mobs. Clearing
 * the den ends them. Nothing is sent at an owner who is offline.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class DenRaids {
    public static final String TAG = "den_raid";
    private static final double REACH = 1500;
    /** Best chance per night, for a den right next to the base. */
    private static final double MAX_CHANCE = 0.6;
    /** Towers are endgame places: nobody is raided before they have a chance to clear one. */
    private static final int FIRST_TIER = 4;
    private static final int RAID_TOD = 14500;
    private static final int LIFETIME = 24000;
    private static final String[] COMPASS = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};

    private DenRaids() {}

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 100 != 23) return;
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), e -> e.getTags().contains(TAG))) {
            if (z.tickCount > LIFETIME && level.getNearestPlayer(z, 32) == null) z.discard();
        }
        HordeState st = HordeState.get(level.getServer());
        long day = level.getDayTime() / 24000L, tod = level.getDayTime() % 24000L;
        if (!st.enabled || !DirectorConfig.denRaids() || st.night || day == st.nightDay || st.lastRaidDay == day || day < st.raidsOffUntil
                || NightPlan.tier(st.week) < FIRST_TIER
                || tod < RAID_TOD || tod > RAID_TOD + 2000) return;
        st.lastRaidDay = day;
        st.touch();
        for (Map.Entry<UUID, BlockPos> team : HordeDirector.homes(level).entrySet()) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(team.getKey());
            ChunkPos den = owner == null ? null : DenSites.nearestUncleared(level, team.getValue());
            if (den == null) continue;
            double closeness = 1 - Math.sqrt(den.getMiddleBlockPosition(0).distSqr(team.getValue().atY(0))) / REACH;
            if (closeness <= 0 || level.getRandom().nextDouble() >= MAX_CHANCE * closeness) continue;
            send(level, st, team.getKey(), team.getValue(), den, closeness, owner);
        }
    }

    /** Sends one party now. Returns the number of mobs spawned (0 when there is no loaded ground on that side). */
    public static int send(ServerLevel level, HordeState st, UUID team, BlockPos home, ChunkPos den, double closeness, ServerPlayer owner) {
        double angle = Math.atan2(den.getMiddleBlockZ() - home.getZ(), den.getMiddleBlockX() - home.getX());
        int size = 4 + NightPlan.tier(st.week) + (int) Math.round(6 * Math.max(0, closeness));
        int n = HordeDirector.spawnRaid(level, st, team, home, angle, size);
        if (n > 0 && owner != null) owner.sendSystemMessage(Component.literal("A raiding party of " + n
                + " is coming from the infested tower to the " + direction(angle) + ".").withStyle(ChatFormatting.RED));
        return n;
    }

    /** Compass name of an angle measured from +x (east) towards +z (south). */
    private static String direction(double angle) {
        int step = Math.floorMod((int) Math.round(angle / (Math.PI / 4)) - 2, 8);
        return COMPASS[step];
    }
}
