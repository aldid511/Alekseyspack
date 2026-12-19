package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the player's stress, 0 to 100. */
public record StressPayload(int stress) implements CustomPacketPayload {
    public static final Type<StressPayload> TYPE = new Type<>(AlekseysHordes.id("stress"));
    public static final StreamCodec<ByteBuf, StressPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StressPayload::stress, StressPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
