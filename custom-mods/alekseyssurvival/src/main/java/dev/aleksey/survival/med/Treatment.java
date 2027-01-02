package dev.aleksey.survival.med;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.food.CanItem;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Medicine used from the body tab or with the heal key, and food and drink from the item menu, straight from where it is carried. It takes as long as from the
 * hand and slows you just as much; hitting, shooting or using something else ends it, and nothing is used up.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Treatment {
    private static final AttributeModifier SLOW = new AttributeModifier(AlekseysSurvival.id("treating"), -0.65, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final Map<ServerPlayer, Treatment> RUNNING = new WeakHashMap<>();

    /** One of what is used. */
    private final ItemStack what;
    private final @Nullable BodyPart part;
    private final int total;
    private int left;

    private Treatment(ServerPlayer p, ItemStack what, @Nullable BodyPart part) {
        this.what = what;
        this.part = part;
        left = total = Math.max(1, what.getUseDuration(p));
    }

    private static @Nullable Med med(ItemStack s) { return s.getItem() instanceof MedItem m ? m.med : null; }

    /** What the item menu offers to use from where it lies. */
    public static boolean usable(ItemStack s) {
        return s.getItem() instanceof MedItem || s.getItem() instanceof RelaxItem || s.has(DataComponents.FOOD) || s.getUseAnimation() == UseAnim.DRINK;
    }

    /** Null when it would do something, else the message why not. */
    private static @Nullable String refusal(ServerPlayer p, ItemStack s) {
        if (s.getItem() instanceof CanItem && !p.isCreative() && CanItem.opener(p) == null) return "no_opener";
        FoodProperties food = s.getFoodProperties(p);
        return food != null && !p.canEat(food.canAlwaysEat()) ? "full" : null;
    }

    /** Client to server: med and part as numbers, -1 = you choose. With no med it is the heal key, which also stops a treatment. */
    public record Request(int med, int part) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(AlekseysSurvival.id("treat"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Request::med, ByteBufCodecs.VAR_INT, Request::part, Request::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void run(ServerPlayer p) {
            if (med >= Med.values().length || part >= BodyPart.values().length) return;
            if (med >= 0) start(p, MedItems.MEDS.get(Med.values()[med]).get().getDefaultInstance(), part < 0 ? null : BodyPart.values()[part]);
            else if (RUNNING.containsKey(p)) stop(p);
            else heal(p);
        }
    }

    /** Server to client: what to show in the hand, empty = nothing any more. */
    public record Show(ItemStack what) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(AlekseysSurvival.id("treating"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Show::what, Show::new);
        /** The client's own state. */
        public static ItemStack now = ItemStack.EMPTY;

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void apply() { now = what; }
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
        if (med != null) start(p, MedItems.MEDS.get(med).get().getDefaultInstance(), null);
        else p.displayClientMessage(Component.translatable("message.alekseyssurvival.heal_" + (Carried.count(p, false).isEmpty() ? "empty" : "nothing")), true);
    }

    public static void start(ServerPlayer p, ItemStack stack, @Nullable BodyPart part) {
        ItemStack what = stack.copyWithCount(1);
        if (!p.isAlive() || !usable(what) || !Carried.has(p, what)) return;
        Med med = med(what);
        String no = med != null ? med.refusal(p) : refusal(p, what);
        if (no != null) {
            if (med != null) MedItem.refuse(p, med, no);
            else p.displayClientMessage(Component.translatable("message.alekseyssurvival.use." + no), true);
            return;
        }
        stop(p);
        p.stopUsingItem();
        RUNNING.put(p, new Treatment(p, what, part));
        MedItem.sound(p.level(), p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.1F);
        show(p, what);
    }

    public static void stop(ServerPlayer p) {
        if (RUNNING.remove(p) == null) return;
        end(p);
    }

    private static void end(ServerPlayer p) {
        slow(p, false);
        MedItem.still(p, false);
        p.displayClientMessage(Component.empty(), true);
        show(p, ItemStack.EMPTY);
    }

    private static void show(ServerPlayer p, ItemStack what) { if (p.connection.hasChannel(Show.TYPE)) PacketDistributor.sendToPlayer(p, new Show(what)); }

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
        Med med = med(t.what);
        if (!p.isAlive() || p.isUsingItem() || Body.of(p).down() && med != Med.COMBAT_STIM) {
            stop(p);
            return;
        }
        slow(p, true);
        if (med != null && med.still) MedItem.still(p, true);
        if (t.left % 5 == 0) MedItem.progress(p, t.what, t.total, t.left);
        if (med == null && t.left % 4 == 0) p.playSound(t.what.getUseAnimation() == UseAnim.DRINK ? t.what.getDrinkingSound() : t.what.getEatingSound(), 0.5f, 1f);
        if (--t.left > 0) return;
        RUNNING.remove(p);
        end(p);
        if ((med != null ? med.refusal(p) : refusal(p, t.what)) != null) return;
        ItemStack one = Carried.take(p, t.what);
        if (one.isEmpty()) return;
        Body.of(p).first = t.part;
        ItemStack before = one.copy(), rest = EventHooks.onItemUseFinish(p, before, 0, one.finishUsingItem(p.level(), p));
        Body.of(p).first = null;
        if (!rest.isEmpty() && !p.getInventory().add(rest)) p.drop(rest, false); // an empty bowl or bottle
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
