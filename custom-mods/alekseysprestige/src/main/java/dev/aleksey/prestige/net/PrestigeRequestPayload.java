package dev.aleksey.prestige.net;

import dev.aleksey.prestige.AlekseysPrestige;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player pressed the Prestige button. */
public record PrestigeRequestPayload() implements CustomPacketPayload {
    public static final Type<PrestigeRequestPayload> TYPE = new Type<>(AlekseysPrestige.id("request"));
    public static final StreamCodec<ByteBuf, PrestigeRequestPayload> CODEC = StreamCodec.unit(new PrestigeRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
