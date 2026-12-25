package dev.aleksey.hordes.director;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.gear.GearScaling;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Hidden advancements (alekseyshordes:milestone/...) that the quest book reads: nights survived, towers cleared, gun tiers. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Milestones {
    private Milestones() {}

    private static final int MAX_GUN_TIER = 5;

    /** Gives a milestone if it exists and the player does not have it yet. */
    public static void grant(ServerPlayer player, String name) {
        AdvancementHolder adv = player.server.getAdvancements().get(
                ResourceLocation.fromNamespaceAndPath(AlekseysHordes.MODID, "milestone/" + name));
        if (adv == null || player.getAdvancements().getOrStartProgress(adv).isDone()) return;
        player.getAdvancements().award(adv, "done");
    }

    /** A tower fell: counts towers in this world, and notes one cleared at full strength. */
    public static void towerCleared(MinecraftServer server, int cleared) {
        boolean late = HordeState.get(server).week >= NightPlan.CAMPAIGN_WEEKS;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (cleared >= 3) grant(p, "den_3");
            if (late) grant(p, "den_h5");
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
        int tier = GearScaling.gunTier(p.getMainHandItem());
        for (int i = 1; i <= Math.min(tier, MAX_GUN_TIER); i++) grant(p, "gun_h" + i);
    }
}
