package dev.aleksey.hordes.med;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.infection.Infection;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Tarkov-style medicine for Triage: using a med on yourself is a short hold-to-use action with an
 * animation (no treatment screen). While it runs you walk slowly, like eating. Splints and surgery
 * (fixing breaks and blacked-out limbs) root you in place instead. The treatment itself is Triage's
 * own, applied at the end on the part that needs it most (Triage's minigame must be off).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class TimedMedicine {
    /** Use time in ticks per Triage medicine kind. Every other kind is held for DEFAULT_TICKS. */
    private static final Map<String, Integer> TICKS = Map.ofEntries(
            Map.entry("BANDAGE", 50),
            Map.entry("TOURNIQUET", 50),
            Map.entry("PAINKILLER", 40),
            Map.entry("ANTIBIOTICS", 40),
            Map.entry("ANTISEPTIC", 50),
            Map.entry("SALVE", 60),
            Map.entry("MEDKIT", 70),
            Map.entry("MORPHINE", 30),
            Map.entry("EPINEPHRINE", 30),
            Map.entry("DECOMPRESS", 60),
            Map.entry("TRANSFUSION", 100),
            // These two fix breaks and blacked-out limbs: you cannot move at all.
            Map.entry("SPLINT", 100),
            Map.entry("SURGERY", 240));

    private static final int DEFAULT_TICKS = 40;

    private static final ResourceLocation ROOT_ID = AlekseysHordes.id("treatment_root");
    private static final AttributeModifier ROOT_SPEED =
            new AttributeModifier(ROOT_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier ROOT_JUMP =
            new AttributeModifier(ROOT_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private TimedMedicine() {}

    /** The Triage kind for this stack (every Triage medicine is hold-to-use), or null if it isn't one. */
    static @Nullable Enum<?> timedKind(ItemStack stack) {
        return TriageBridge.kind(stack);
    }

    static int ticks(Enum<?> kind) {
        return TICKS.getOrDefault(kind.name(), DEFAULT_TICKS);
    }

    static boolean rooted(Enum<?> kind) {
        return kind.name().equals("SPLINT") || kind.name().equals("SURGERY");
    }

    /** Triage doesn't know about zombie infection, so antibiotics also have work when only that is present. */
    private static boolean curesInfection(ServerPlayer sp, Enum<?> kind) {
        return kind.name().equals("ANTIBIOTICS") && Infection.infected(sp);
    }

    // Runs before Triage's own right-click handler and cancels it, so Triage never opens its screen.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        Enum<?> kind = timedKind(stack);
        if (kind == null || player.isShiftKeyDown()) return; // crouch keeps Triage's special uses
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (player.getCooldowns().isOnCooldown(stack.getItem()) || player.isUsingItem()) return;
        if (player instanceof ServerPlayer sp && !TriageBridge.hasWork(sp, kind) && !curesInfection(sp, kind)) {
            // Let Triage say why ("nothing to treat", creative, ...) and stop the client's animation.
            TriageBridge.refuse(sp, kind, event.getHand());
            sp.getCooldowns().addCooldown(stack.getItem(), 20);
            PacketDistributor.sendToPlayer(sp, StopTreatmentPayload.INSTANCE);
            return;
        }
        player.startUsingItem(event.getHand());
        if (!player.level().isClientSide) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.1F);
        }
    }

    @SubscribeEvent
    public static void onStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player)) return;
        Enum<?> kind = timedKind(event.getItem());
        if (kind != null) event.setDuration(ticks(kind));
    }

    @SubscribeEvent
    public static void onTick(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Enum<?> kind = timedKind(event.getItem());
        if (kind == null) return;
        if (rooted(kind)) root(player, true);
        if (player instanceof ServerPlayer sp && event.getDuration() % 5 == 0) {
            int total = ticks(kind);
            showProgress(sp, Component.translatableWithFallback("alekseyshordes.treat." + kind.name().toLowerCase(), "Using"),
                    total - event.getDuration(), total);
        }
    }

    /** Label and a ten-step progress bar above the hotbar. */
    static void showProgress(ServerPlayer sp, Component label, int done, int total) {
        int filled = Math.max(0, Math.min(10, Math.round(10F * done / total)));
        Component bar = Component.literal("▌".repeat(filled)).withStyle(ChatFormatting.GREEN)
                .append(Component.literal("▌".repeat(10 - filled)).withStyle(ChatFormatting.DARK_GRAY));
        sp.displayClientMessage(label.copy().append(" ").append(bar), true);
    }

    @SubscribeEvent
    public static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Enum<?> kind = timedKind(event.getItem());
        if (kind == null) return;
        root(player, false);
        if (player instanceof ServerPlayer sp) {
            InteractionHand hand = sp.getUsedItemHand();
            boolean infected = curesInfection(sp, kind);
            if (!infected || TriageBridge.hasWork(sp, kind)) TriageBridge.treat(sp, kind, hand);
            else if (!sp.isCreative()) sp.getItemInHand(hand).shrink(1); // nothing for Triage to do or consume
            if (infected) Infection.cure(sp);
            sp.displayClientMessage(Component.empty(), true);
        }
    }

    @SubscribeEvent
    public static void onStop(LivingEntityUseItemEvent.Stop event) {
        if (event.getEntity() instanceof Player player && timedKind(event.getItem()) != null) {
            root(player, false);
            if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.empty(), true);
        }
    }

    /** Safety net: never leave a player rooted if the use ended some other way (swap, death, drop). */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.tickCount % 10 != 0) return;
        ItemStack using = player.getUseItem();
        if (!player.isUsingItem() || timedKind(using) == null && !(using.getItem() instanceof MedItem)) root(player, false);
    }

    static void root(Player player, boolean on) {
        apply(player.getAttribute(Attributes.MOVEMENT_SPEED), ROOT_SPEED, on);
        apply(player.getAttribute(Attributes.JUMP_STRENGTH), ROOT_JUMP, on);
    }

    private static void apply(@Nullable AttributeInstance attr, AttributeModifier mod, boolean on) {
        if (attr == null) return;
        boolean has = attr.hasModifier(mod.id());
        if (on && !has) attr.addTransientModifier(mod);
        else if (!on && has) attr.removeModifier(mod.id());
    }
}
