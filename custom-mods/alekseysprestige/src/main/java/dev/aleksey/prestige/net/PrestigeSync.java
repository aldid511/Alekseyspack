package dev.aleksey.prestige.net;

import dev.aleksey.prestige.AlekseysPrestige;
import dev.aleksey.prestige.PrestigeActions;
import dev.aleksey.prestige.client.PrestigeState;
import dev.aleksey.prestige.data.PlayerPrestige;
import dev.aleksey.prestige.data.PrestigeData;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Sends a player's prestige numbers to their client on login and after every change. */
public final class PrestigeSync {
    private PrestigeSync() {}

    public static void send(ServerPlayer player) {
        PlayerPrestige p = PrestigeData.get(player.server).of(player.getUUID());
        PacketDistributor.sendToPlayer(player, new PrestigeSyncPayload(p.xp, p.xpNeeded(), p.rank, p.points,
                p.pendingPoints, p.highestTier, p.currentTier, p.earnedPreview(), p.perks.clone()));
    }

    @EventBusSubscriber(modid = AlekseysPrestige.MODID)
    public static final class GameEvents {
        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer sp) send(sp);
        }
    }

    @EventBusSubscriber(modid = AlekseysPrestige.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            var registrar = event.registrar("1");
            registrar.playToClient(PrestigeSyncPayload.TYPE, PrestigeSyncPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> PrestigeState.update(payload)));
            registrar.playToServer(BuyPerkPayload.TYPE, BuyPerkPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer sp) PrestigeActions.buyPerk(sp, payload.perk());
                    }));
            registrar.playToServer(PrestigeRequestPayload.TYPE, PrestigeRequestPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer sp) PrestigeActions.prestige(sp);
                    }));
        }
    }
}
