package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: health of the player's own Home Block and refractories, for the HUD panel.
 * {@code alert} names a defense kind that just came under attack (empty if none).
 */
public record DefenseStatusPayload(List<Line> lines, String alert) implements CustomPacketPayload {
    public static final Type<DefenseStatusPayload> TYPE = new Type<>(AlekseysHordes.id("defense_status"));

    /** One row: defense kind id, current and max health, and whether it was hit in the last few seconds. */
    public record Line(String kind, int health, int maxHealth, boolean underAttack) {
        public static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::kind,
                ByteBufCodecs.VAR_INT, Line::health,
                ByteBufCodecs.VAR_INT, Line::maxHealth,
                ByteBufCodecs.BOOL, Line::underAttack,
                Line::new);
    }

    public static final StreamCodec<ByteBuf, DefenseStatusPayload> CODEC = StreamCodec.composite(
            Line.CODEC.apply(ByteBufCodecs.list()), DefenseStatusPayload::lines,
            ByteBufCodecs.STRING_UTF8, DefenseStatusPayload::alert,
            DefenseStatusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
