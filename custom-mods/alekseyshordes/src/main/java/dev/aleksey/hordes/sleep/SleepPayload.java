package dev.aleksey.hordes.sleep;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: a den sleeper's state for the pose renderer.
 * state 0 = asleep, 1 = waking (getting up over {@code ticks}), 2 = awake (drop the pose).
 */
public record SleepPayload(int entityId, int state, int pose, int ticks) implements CustomPacketPayload {
    public static final int ASLEEP = 0, WAKING = 1, AWAKE = 2;
    public static final Type<SleepPayload> TYPE = new Type<>(AlekseysHordes.id("sleep_state"));
    public static final StreamCodec<ByteBuf, SleepPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SleepPayload::entityId,
            ByteBufCodecs.VAR_INT, SleepPayload::state,
            ByteBufCodecs.VAR_INT, SleepPayload::pose,
            ByteBufCodecs.VAR_INT, SleepPayload::ticks,
            SleepPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
