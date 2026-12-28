package dev.aleksey.survival.med;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.body.Body;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * One medicine ({@link Med}): hold right-click, no treatment screen. You walk slowly meanwhile, like eating; splints,
 * casts and surgery hold you in place.
 */
public class MedItem extends Item {
    private static final ResourceLocation STILL = AlekseysSurvival.id("treatment");
    private static final AttributeModifier STOP = new AttributeModifier(STILL, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    public final Med med;

    public MedItem(Med med, Properties props) {
        super(props);
        this.med = med;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return med.useTicks(); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        String no = player instanceof ServerPlayer sp ? med.refusal(sp) : null;
        if (no != null) {
            ServerPlayer sp = (ServerPlayer) player;
            refuse(sp, med, no);
            if (sp.connection.hasChannel(Refused.TYPE)) PacketDistributor.sendToPlayer(sp, new Refused()); // the client already started
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (!level.isClientSide) sound(level, player, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.1F);
        return InteractionResultHolder.consume(stack);
    }

    static void refuse(ServerPlayer p, Med med, String why) {
        int wait = Body.of(p).waits.getOrDefault(med.id, 0);
        p.displayClientMessage(Component.translatable("message.alekseyssurvival.med." + why, (wait + 1199) / 1200), true);
    }

    static void progress(ServerPlayer p, Med med, int remaining) {
        int total = med.useTicks(), filled = Math.clamp(Math.round(10F * (total - remaining) / total), 0, 10);
        p.displayClientMessage(MedItems.MEDS.get(med).get().getDescription().copy().append(" ")
                .append(Component.literal("▌".repeat(filled)).withStyle(ChatFormatting.GREEN))
                .append(Component.literal("▌".repeat(10 - filled)).withStyle(ChatFormatting.DARK_GRAY)), true);
    }

    static void sound(Level level, LivingEntity at, net.minecraft.sounds.SoundEvent sound, float pitch) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, 0.7F, pitch);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(user instanceof Player player)) return;
        if (med.still) still(player, true);
        if (player instanceof ServerPlayer sp && remaining % 5 == 0) progress(sp, med, remaining);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(user instanceof Player player)) return;
        still(player, false);
        if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.empty(), true);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof Player player) still(player, false);
        if (user instanceof ServerPlayer sp) {
            med.apply(sp);
            if (!sp.isCreative()) stack.shrink(1);
            sp.displayClientMessage(Component.empty(), true);
            sound(level, sp, SoundEvents.BREWING_STAND_BREW, 1.3F);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyssurvival.med." + med.id).withStyle(ChatFormatting.GRAY));
        SurvivalConfig.MedNumbers n = SurvivalConfig.MEDS.get(med);
        int off = (int) Math.max(SurvivalConfig.get(n.infection()), SurvivalConfig.get(n.stress())), wait = (int) Math.ceil(SurvivalConfig.get(n.waitMinutes()));
        if (wait > 0) tip.add(Component.translatable("tooltip.alekseyssurvival.takes_off", off, wait).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.alekseyssurvival.tier", med.tier).withStyle(ChatFormatting.DARK_GRAY));
    }

    static void still(Player player, boolean on) {
        for (var which : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            AttributeInstance a = player.getAttribute(which);
            if (a == null || a.hasModifier(STILL) == on) continue;
            if (on) a.addTransientModifier(STOP);
            else a.removeModifier(STILL);
        }
    }

    /** Server to client: there is nothing to treat, stop the animation. */
    public record Refused() implements CustomPacketPayload {
        public static final Type<Refused> TYPE = new Type<>(AlekseysSurvival.id("refused"));
        public static final StreamCodec<ByteBuf, Refused> CODEC = StreamCodec.unit(new Refused());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID)
    public static final class Events {
        /** Never leave a player held in place if the use ended some other way (swap, death, drop). */
        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            Player p = event.getEntity();
            if (p.tickCount % 10 == 0 && !(p.getUseItem().getItem() instanceof MedItem) && !(p instanceof ServerPlayer sp && Treatment.running(sp))) still(p, false);
        }

        /** The grey sweep over the icon isn't saved by the game; the real wait is. */
        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer p)) return;
            Body body = Body.of(p);
            MedItems.MEDS.forEach((med, item) -> {
                Integer left = body.waits.get(med.id);
                if (left != null) p.getCooldowns().addCooldown(item.get(), left);
            });
        }
    }
}
