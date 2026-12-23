package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the "THE HORDE" counter while a night runs, and the next horde (name, days until it, -1 = off). */
public record HordeStatusPayload(boolean active, int alive, int left, String next, int days) implements CustomPacketPayload {
    public static final Type<HordeStatusPayload> TYPE = new Type<>(AlekseysHordes.id("horde_status"));

    public static final StreamCodec<ByteBuf, HordeStatusPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HordeStatusPayload::active,
            ByteBufCodecs.VAR_INT, HordeStatusPayload::alive,
            ByteBufCodecs.VAR_INT, HordeStatusPayload::left,
            ByteBufCodecs.STRING_UTF8, HordeStatusPayload::next,
            ByteBufCodecs.VAR_INT, HordeStatusPayload::days,
            HordeStatusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
