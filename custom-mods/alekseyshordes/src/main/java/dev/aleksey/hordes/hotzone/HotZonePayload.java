package dev.aleksey.hordes.hotzone;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server to client: what a hot zone shows this player. Radius only counts for {@link #ZONE}, the spot not for {@link #NONE}. */
public record HotZonePayload(int what, double x, double y, double z, double radius) implements CustomPacketPayload {
    /** The zone around this middle; out of every zone; green ripples; red ripples; the pulse of normal world. */
    public static final int ZONE = 0, NONE = 1, GREEN = 2, RED = 3, PULSE = 4;

    public static final Type<HotZonePayload> TYPE = new Type<>(AlekseysHordes.id("hot_zone"));
    public static final StreamCodec<ByteBuf, HotZonePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HotZonePayload::what, ByteBufCodecs.DOUBLE, HotZonePayload::x, ByteBufCodecs.DOUBLE, HotZonePayload::y,
            ByteBufCodecs.DOUBLE, HotZonePayload::z, ByteBufCodecs.DOUBLE, HotZonePayload::radius, HotZonePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    static void send(ServerPlayer player, int what, Vec3 at, double radius) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, new HotZonePayload(what, at.x, at.y, at.z, radius));
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional().playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() ->
                    dev.aleksey.hordes.client.hotzone.HotZoneFx.receive(payload)));
        }
    }
}
