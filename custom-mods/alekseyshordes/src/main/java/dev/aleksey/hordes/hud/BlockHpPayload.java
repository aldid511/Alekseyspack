package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: hit points left and full hit points of the block the player looks at; max 0 means no block to show. */
public record BlockHpPayload(int left, int max) implements CustomPacketPayload {
    public static final Type<BlockHpPayload> TYPE = new Type<>(AlekseysHordes.id("block_hp"));
    public static final StreamCodec<ByteBuf, BlockHpPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BlockHpPayload::left, ByteBufCodecs.VAR_INT, BlockHpPayload::max, BlockHpPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
