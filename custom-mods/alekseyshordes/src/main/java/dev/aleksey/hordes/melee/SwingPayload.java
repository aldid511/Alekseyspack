package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client to server: the attack button with a melee weapon. What = {@link #CANCEL}, {@link #PRESS}, {@link #QUICK} or {@link #HELD}. */
public record SwingPayload(int what) implements CustomPacketPayload {
    public static final int CANCEL = 0, PRESS = 1, QUICK = 2, HELD = 3;

    public static final Type<SwingPayload> TYPE = new Type<>(AlekseysHordes.id("swing"));
    public static final StreamCodec<ByteBuf, SwingPayload> CODEC = ByteBufCodecs.VAR_INT.map(SwingPayload::new, SwingPayload::what);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Server to client: a player draws back or swings. Sent to those who see it, and to the swinger when it is refused. */
    public record Show(int player, int what) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(AlekseysHordes.id("swing_show"));
        public static final StreamCodec<ByteBuf, Show> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Show::player, ByteBufCodecs.VAR_INT, Show::what, Show::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional()
                    .playToServer(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer p) Swings.button(p, payload.what());
                    }))
                    .playToClient(Show.TYPE, Show.CODEC, (payload, context) -> context.enqueueWork(() ->
                            dev.aleksey.hordes.melee.client.SwingClient.show(payload.player(), payload.what())));
        }
    }
}
