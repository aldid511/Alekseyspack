package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the "THE HORDE" counter shown above the defense panel while a night runs. */
public record HordeStatusPayload(boolean active, int alive, int left) implements CustomPacketPayload {
    public static final Type<HordeStatusPayload> TYPE = new Type<>(AlekseysHordes.id("horde_status"));

    public static final StreamCodec<ByteBuf, HordeStatusPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HordeStatusPayload::active,
            ByteBufCodecs.VAR_INT, HordeStatusPayload::alive,
            ByteBufCodecs.VAR_INT, HordeStatusPayload::left,
            HordeStatusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
