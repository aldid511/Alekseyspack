package dev.aleksey.survival.med;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Medicine used from the body tab or with the heal key, straight from where it is carried. It takes as long as from the
 * hand and slows you just as much; hitting, shooting or using something else ends it, and nothing is used up.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Treatment {
    private static final AttributeModifier SLOW = new AttributeModifier(AlekseysSurvival.id("treating"), -0.65, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final Map<ServerPlayer, Treatment> RUNNING = new WeakHashMap<>();

    private final Med med;
    private final @Nullable BodyPart part;
    private int left;

    private Treatment(Med med, @Nullable BodyPart part) {
        this.med = med;
        this.part = part;
        left = med.useTicks();
    }

    /** Client to server: med and part as numbers, -1 = you choose. With no med it is the heal key, which also stops a treatment. */
    public record Request(int med, int part) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(AlekseysSurvival.id("treat"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Request::med, ByteBufCodecs.VAR_INT, Request::part, Request::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void run(ServerPlayer p) {
            if (med >= Med.values().length || part >= BodyPart.values().length) return;
            if (med >= 0) start(p, Med.values()[med], part < 0 ? null : BodyPart.values()[part]);
            else if (RUNNING.containsKey(p)) stop(p);
            else heal(p);
        }
    }

    /** Server to client: which medicine to show in the hand, -1 = none any more. */
    public record Show(int med) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(AlekseysSurvival.id("treating"));
        public static final StreamCodec<ByteBuf, Show> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Show::med, Show::new);
        /** The client's own state. */
        public static Med now;

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void apply() { now = med < 0 || med >= Med.values().length ? null : Med.values()[med]; }
    }

    public static boolean running(ServerPlayer p) { return RUNNING.containsKey(p); }

    /** The heal key: the worst thing first, with the best medicine in hotbar, main rows and rig. */
    public static @Nullable Med choose(ServerPlayer p) {
        Body b = Body.of(p);
        var carried = Carried.count(p, false);
        if (b.down()) return carried.containsKey(Med.COMBAT_STIM) && Med.COMBAT_STIM.refusal(p) == null ? Med.COMBAT_STIM : null;
        for (Need need : Need.values()) {
            if (!need.urgent(b)) continue;
            for (Med med : need.meds) if (carried.containsKey(med) && med.refusal(p) == null) return med;
        }
        return null;
    }

    private static void heal(ServerPlayer p) {
        Med med = choose(p);
        if (med != null) start(p, med, null);
        else p.displayClientMessage(Component.translatable("message.alekseyssurvival.heal_" + (Carried.count(p, false).isEmpty() ? "empty" : "nothing")), true);
    }

    static void start(ServerPlayer p, Med med, @Nullable BodyPart part) {
        if (!p.isAlive() || !Carried.count(p, true).containsKey(med)) return;
        String no = med.refusal(p);
        if (no != null) {
            MedItem.refuse(p, med, no);
            return;
        }
        stop(p);
        p.stopUsingItem();
        RUNNING.put(p, new Treatment(med, part));
        MedItem.sound(p.level(), p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.1F);
        show(p, med.ordinal());
    }

    public static void stop(ServerPlayer p) {
        if (RUNNING.remove(p) == null) return;
        end(p);
    }

    private static void end(ServerPlayer p) {
        slow(p, false);
        MedItem.still(p, false);
        p.displayClientMessage(Component.empty(), true);
        show(p, -1);
    }

    private static void show(ServerPlayer p, int med) { if (p.connection.hasChannel(Show.TYPE)) PacketDistributor.sendToPlayer(p, new Show(med)); }

    private static void slow(ServerPlayer p, boolean on) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || speed.hasModifier(SLOW.id()) == on) return;
        if (on) speed.addTransientModifier(SLOW);
        else speed.removeModifier(SLOW.id());
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Treatment t = RUNNING.get(p);
        if (t == null) return;
        if (!p.isAlive() || p.isUsingItem() || Body.of(p).down() && t.med != Med.COMBAT_STIM) {
            stop(p);
            return;
        }
        slow(p, true);
        if (t.med.still) MedItem.still(p, true);
        if (t.left % 5 == 0) MedItem.progress(p, t.med, t.left);
        if (--t.left > 0) return;
        RUNNING.remove(p);
        end(p);
        if (t.med.refusal(p) != null || !Carried.take(p, t.med)) return;
        t.med.apply(p, t.part);
        MedItem.sound(p.level(), p, SoundEvents.BREWING_STAND_BREW, 1.3F);
        p.containerMenu.broadcastChanges();
    }

    @SubscribeEvent
    public static void hit(AttackEntityEvent event) { if (event.getEntity() instanceof ServerPlayer p) stop(p); }

    /** Arrows and every gun's bullets. */
    @SubscribeEvent
    public static void shot(EntityJoinLevelEvent event) {
        if (!RUNNING.isEmpty() && event.getEntity() instanceof Projectile shot && shot.getOwner() instanceof ServerPlayer p) stop(p);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) stop(p); }
}
