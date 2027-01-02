package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.hud.DefenseHud;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Home Block's screen, server side: what it shows (health and refractories) and the pick-up button. The warning
 * before picking up can be switched off until a death without the block is final.
 */
public final class HomeScreen {
    /** Persistent player data: they unticked "show this warning again". */
    private static final String HIDE_WARNING = "alekseyshordes_hide_pickup_warning";
    private static final double REACH = 10;

    private HomeScreen() {}

    public record Row(String kind, int health, int maxHealth, int distance, String direction, boolean lit) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.of((b, r) -> {
            ByteBufCodecs.STRING_UTF8.encode(b, r.kind);
            b.writeInt(r.health);
            b.writeInt(r.maxHealth);
            b.writeInt(r.distance);
            ByteBufCodecs.STRING_UTF8.encode(b, r.direction);
            b.writeBoolean(r.lit);
        }, b -> new Row(ByteBufCodecs.STRING_UTF8.decode(b), b.readInt(), b.readInt(), b.readInt(),
                ByteBufCodecs.STRING_UTF8.decode(b), b.readBoolean()));
    }

    /** Server to client. Confirm = they sneak-clicked, so the screen opens on the warning. */
    public record Open(BlockPos pos, int health, int maxHealth, int range, boolean night, boolean hardcore, boolean warn,
                       boolean confirm, List<Row> refractories) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(AlekseysHordes.id("home_screen"));
        private static final StreamCodec<ByteBuf, List<Row>> ROWS = Row.CODEC.apply(ByteBufCodecs.list());
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.of((b, o) -> {
            BlockPos.STREAM_CODEC.encode(b, o.pos);
            b.writeInt(o.health);
            b.writeInt(o.maxHealth);
            b.writeInt(o.range);
            b.writeBoolean(o.night);
            b.writeBoolean(o.hardcore);
            b.writeBoolean(o.warn);
            b.writeBoolean(o.confirm);
            ROWS.encode(b, o.refractories);
        }, b -> new Open(BlockPos.STREAM_CODEC.decode(b), b.readInt(), b.readInt(), b.readInt(), b.readBoolean(),
                b.readBoolean(), b.readBoolean(), b.readBoolean(), ROWS.decode(b)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: pick the Home Block up. */
    public record PickUp(BlockPos pos, boolean showAgain) implements CustomPacketPayload {
        public static final Type<PickUp> TYPE = new Type<>(AlekseysHordes.id("home_pick_up"));
        public static final StreamCodec<ByteBuf, PickUp> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, PickUp::pos, ByteBufCodecs.BOOL, PickUp::showAgain, PickUp::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static boolean warns(ServerPlayer player) {
        return HordeState.get(player.server).hardcore || !player.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG).getBoolean(HIDE_WARNING);
    }

    /** True if the warning is shown first, so the Home Block must stay for now. */
    static boolean askToPickUp(ServerPlayer player, BlockPos pos) {
        return !player.isCreative() && warns(player) && open(player, pos, true);
    }

    /** Opens the screen. False if this client can't show it. */
    static boolean open(ServerPlayer player, BlockPos pos, boolean confirm) {
        if (player.connection == null || !player.connection.hasChannel(Open.TYPE)
                || !(player.level().getBlockEntity(pos) instanceof DefenseBlockEntity be)) return false;
        DefenseRegistry reg = DefenseRegistry.get(player.server);
        List<Row> rows = new ArrayList<>();
        reg.ownedBy(player.getUUID()).stream().filter(e -> !e.kind().isHome())
                .sorted(Comparator.comparingInt(e -> e.kind().ordinal()))
                .forEach(e -> {
                    boolean here = e.dimension().equals(player.level().dimension());
                    rows.add(new Row(e.kind().id(), DefenseHud.health(player.server, e), e.kind().maxHealth(),
                            here ? Refractories.distance(pos, e.pos()) : -1, here ? direction(pos, e.pos()) : "",
                            Refractories.lit(reg, e)));
                });
        PacketDistributor.sendToPlayer(player, new Open(pos, be.health(), be.kind().maxHealth(), DirectorConfig.refractoryRange(),
                HordeState.get(player.server).night && !player.isCreative(), HordeState.get(player.server).hardcore,
                !player.isCreative() && warns(player), confirm, rows));
        return true;
    }

    private static String direction(BlockPos from, BlockPos to) {
        String[] names = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
        double angle = Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX());
        return names[Math.floorMod((int) Math.round(angle / (Math.PI / 4)), 8)];
    }

    /** Checked again here: the screen may be old, and a client can send anything. */
    private static void pickUp(ServerPlayer player, PickUp request) {
        BlockPos pos = request.pos();
        if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(pos.getCenter()) > REACH * REACH
                || !(player.level().getBlockEntity(pos) instanceof DefenseBlockEntity be) || !player.getUUID().equals(be.owner())
                || !(be.getBlockState().getBlock() instanceof DefenseBlock block) || !block.kind().isHome()
                || !player.isCreative() && HordeState.get(player.server).night) return;
        if (!HordeState.get(player.server).hardcore) {
            var data = player.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG);
            data.putBoolean(HIDE_WARNING, !request.showAgain());
            player.getPersistentData().put(ServerPlayer.PERSISTED_NBT_TAG, data);
        }
        block.pickUp(player.serverLevel(), pos, player, be);
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional()
                    .playToClient(Open.TYPE, Open.CODEC, (payload, context) -> context.enqueueWork(() ->
                            dev.aleksey.hordes.client.HomeBlockScreen.show(payload)))
                    .playToServer(PickUp.TYPE, PickUp.CODEC, (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer p) pickUp(p, payload);
                    }));
        }
    }
}
