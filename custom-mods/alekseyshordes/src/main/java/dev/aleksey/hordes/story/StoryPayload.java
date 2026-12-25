package dev.aleksey.hordes.story;

import dev.aleksey.hordes.AlekseysHordes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server to client: play a story moment on this player's screen. What = the scream, a groan, a question about the Home
 * Block, or "scene:" and the name of a boss scene. Angle = the direction it comes from, radians from east to south.
 */
public record StoryPayload(String what, double angle) implements CustomPacketPayload {
    static final String SCREAM = "scream", GROAN = "groan", SCENE = "scene:", ASK = "ask:";

    public static final Type<StoryPayload> TYPE = new Type<>(AlekseysHordes.id("story"));
    public static final StreamCodec<ByteBuf, StoryPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StoryPayload::what, ByteBufCodecs.DOUBLE, StoryPayload::angle, StoryPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    static void send(ServerPlayer player, String what, double angle) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, new StoryPayload(what, angle));
    }

    /** Client to server: the answer to a question about the Home Block. */
    public record Answer(boolean yes) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(AlekseysHordes.id("story_answer"));
        public static final StreamCodec<ByteBuf, Answer> CODEC = ByteBufCodecs.BOOL.map(Answer::new, Answer::yes);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional()
                    .playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() ->
                            dev.aleksey.hordes.client.scene.StoryClient.handle(payload.what(), payload.angle())))
                    .playToServer(Answer.TYPE, Answer.CODEC, (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer p) HomePrompt.answer(p, payload.yes());
                    }));
        }
    }
}
