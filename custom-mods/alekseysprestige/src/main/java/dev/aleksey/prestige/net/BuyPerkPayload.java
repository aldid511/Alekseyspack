package dev.aleksey.prestige.net;

import dev.aleksey.prestige.AlekseysPrestige;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: buy the next level of a perk (by Perk ordinal). The server checks everything. */
public record BuyPerkPayload(int perk) implements CustomPacketPayload {
    public static final Type<BuyPerkPayload> TYPE = new Type<>(AlekseysPrestige.id("buy_perk"));
    public static final StreamCodec<ByteBuf, BuyPerkPayload> CODEC =
            ByteBufCodecs.VAR_INT.map(BuyPerkPayload::new, BuyPerkPayload::perk);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
