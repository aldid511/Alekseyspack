package dev.aleksey.survival.body;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.client.ClientBody;
import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.PocketCraft;
import dev.aleksey.survival.gear.WornSync;
import dev.aleksey.survival.med.MedItem;
import dev.aleksey.survival.med.Treatment;
import dev.aleksey.survival.rest.Seat;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server to client: the player's own body and bars, sent when something on screen changes. Also registers this mod's other messages. */
public record BodyPayload(CompoundTag body) implements CustomPacketPayload {
    public static final Type<BodyPayload> TYPE = new Type<>(AlekseysSurvival.id("body"));
    public static final StreamCodec<ByteBuf, BodyPayload> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, BodyPayload::body, BodyPayload::new);
    private static final Map<UUID, CompoundTag> SENT = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    static void send(ServerPlayer p, Body body) {
        CompoundTag now = body.forClient(p);
        if (now.equals(SENT.put(p.getUUID(), now)) || !p.connection.hasChannel(TYPE)) return;
        PacketDistributor.sendToPlayer(p, new BodyPayload(now));
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            var r = event.registrar("1").optional();
            r.playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> ClientBody.update(payload.body())));
            r.playToClient(MedItem.Refused.TYPE, MedItem.Refused.CODEC, (payload, context) -> context.enqueueWork(() -> context.player().stopUsingItem()));
            r.playToClient(WornSync.TYPE, WornSync.CODEC, (payload, context) -> context.enqueueWork(() -> payload.apply(context.player().level(), context.player())));
            r.playToServer(GearAction.TYPE, GearAction.CODEC, (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer p) payload.run(p);
            }));
            r.playToClient(PocketCraft.Sync.TYPE, PocketCraft.Sync.CODEC, (payload, context) -> context.enqueueWork(payload::apply));
            r.playToClient(Treatment.Show.TYPE, Treatment.Show.CODEC, (payload, context) -> context.enqueueWork(payload::apply));
            r.playToServer(Treatment.Request.TYPE, Treatment.Request.CODEC, (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer p) payload.run(p);
            }));
            r.playToServer(Seat.SitDown.TYPE, Seat.SitDown.CODEC, (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer p) Seat.onGround(p);
            }));
        }
    }

    /** A new or forgetful client gets everything again. */
    @EventBusSubscriber(modid = AlekseysSurvival.MODID)
    public static final class Forget {
        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { SENT.remove(event.getEntity().getUUID()); }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); }
    }
}
