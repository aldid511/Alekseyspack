package dev.aleksey.hordes.med;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server to client: the treatment was refused, stop the use animation that the client started. */
public record StopTreatmentPayload() implements CustomPacketPayload {
    public static final StopTreatmentPayload INSTANCE = new StopTreatmentPayload();
    public static final Type<StopTreatmentPayload> TYPE = new Type<>(AlekseysHordes.id("stop_treatment"));
    public static final StreamCodec<ByteBuf, StopTreatmentPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional().playToClient(TYPE, CODEC,
                    (payload, context) -> context.enqueueWork(() -> context.player().stopUsingItem()));
        }
    }
}
