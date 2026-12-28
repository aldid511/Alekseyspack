package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server to client: what a player wears. The player gets top, gloves, backpack and rig with their contents (a chest
 * screen does not send the armor slots); everyone around only learns how it looks.
 */
public record WornSync(int player, List<ItemStack> pieces) implements CustomPacketPayload {
    private static final Place[] SENT = {Place.TOP, Place.GLOVES, Place.BACK, Place.BODY};
    public static final Type<WornSync> TYPE = new Type<>(AlekseysSurvival.id("worn"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WornSync> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WornSync::player,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(SENT.length)), WornSync::pieces, WornSync::new);
    private static final Map<UUID, List<ItemStack>> LAST = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Client side. */
    public void apply(Level level, Player self) {
        if (!(level.getEntity(player) instanceof Player p)) return;
        for (int i = 0; i < pieces.size(); i++) if (SENT[i].vanilla == null || p == self) Worn.setRaw(p, SENT[i], pieces.get(i));
    }

    private static List<ItemStack> pieces(ServerPlayer p, boolean contents) {
        List<ItemStack> out = new ArrayList<>();
        for (Place place : SENT) {
            ItemStack piece = Worn.get(p, place).copy();
            if (!contents) {
                piece.remove(Gear.GRID.get());
                piece.remove(Gear.POCKETS.get());
            }
            out.add(piece);
        }
        return out;
    }

    /** Sends what changed since the last time. */
    static void now(ServerPlayer p) {
        if (!p.connection.hasChannel(TYPE)) return;
        List<ItemStack> last = LAST.get(p.getUUID());
        boolean look = last == null, any = look;
        for (int i = 0; i < SENT.length && !look; i++) {
            ItemStack piece = Worn.get(p, SENT[i]);
            look = !ItemStack.isSameItem(last.get(i), piece);
            any |= look || !ItemStack.matches(last.get(i), piece);
        }
        if (!any) return;
        List<ItemStack> pieces = pieces(p, true);
        LAST.put(p.getUUID(), pieces);
        PacketDistributor.sendToPlayer(p, new WornSync(p.getId(), pieces));
        if (look) PacketDistributor.sendToPlayersTrackingEntity(p, new WornSync(p.getId(), pieces(p, false)));
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID)
    public static final class Events {
        @SubscribeEvent
        public static void tick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 5 == 0) now(p);
        }

        @SubscribeEvent
        public static void seen(PlayerEvent.StartTracking event) {
            if (event.getTarget() instanceof ServerPlayer p && event.getEntity() instanceof ServerPlayer to && to.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(to, new WornSync(p.getId(), pieces(p, false)));
            }
        }

        /** The client starts with a new, empty player. */
        @SubscribeEvent
        public static void login(PlayerEvent.PlayerLoggedInEvent event) { LAST.remove(event.getEntity().getUUID()); }

        @SubscribeEvent
        public static void respawn(PlayerEvent.PlayerRespawnEvent event) { LAST.remove(event.getEntity().getUUID()); }

        @SubscribeEvent
        public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { LAST.remove(event.getEntity().getUUID()); }

        @SubscribeEvent
        public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { LAST.remove(event.getEntity().getUUID()); }
    }
}
