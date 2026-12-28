package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server to client: the map pieces known (a bit each, -1 in a world without the map), and whether to open the map. */
public record MapPayload(int known, boolean open) implements CustomPacketPayload {
    public static final Type<MapPayload> TYPE = new Type<>(AlekseysHordes.id("map"));
    public static final StreamCodec<ByteBuf, MapPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, MapPayload::known, ByteBufCodecs.BOOL, MapPayload::open, MapPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional().playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() ->
                    dev.aleksey.hordes.client.MapScreen.receive(payload.known(), payload.open())));
        }
    }
}
