package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The 2x2 crafting of your own inventory while another screen is open. It is the real one, so every recipe and mod counts. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class PocketCraft {
    private static final int SLOTS = 5; // the result, then the four fields
    private static List<ItemStack> shown = List.of();

    private PocketCraft() {}

    /** Server to client: the five slots, which the game itself only sends while the inventory is open. */
    public record Sync(List<ItemStack> slots) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(AlekseysSurvival.id("pocket_craft"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS)), Sync::slots, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void apply() { shown = slots; }
    }

    /** Client side. */
    public static ItemStack shown(int slot) { return slot < shown.size() ? shown.get(slot) : ItemStack.EMPTY; }

    /** button: 0 = left, 1 = right, 2 = shift-click. */
    static void click(ServerPlayer p, AbstractContainerMenu open, int slot, int button) {
        AbstractContainerMenu own = p.inventoryMenu;
        if (open == own || slot < 0 || slot >= SLOTS || button < 0 || button > 2) return;
        own.setCarried(open.getCarried());
        own.clicked(slot, button == 1 ? 1 : 0, button == 2 ? ClickType.QUICK_MOVE : ClickType.PICKUP, p);
        open.setCarried(own.getCarried());
        own.setCarried(ItemStack.EMPTY);
        send(p);
    }

    private static void send(ServerPlayer p) {
        if (!p.connection.hasChannel(Sync.TYPE)) return;
        List<ItemStack> now = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) now.add(p.inventoryMenu.slots.get(i).getItem().copy());
        PacketDistributor.sendToPlayer(p, new Sync(now));
    }

    /** What lies in the four fields, taken out of them. */
    static List<ItemStack> empty(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 1; i < SLOTS; i++) {
            Slot slot = p.inventoryMenu.slots.get(i);
            if (!slot.hasItem()) continue;
            out.add(slot.getItem());
            slot.set(ItemStack.EMPTY);
        }
        return out;
    }

    /** As when you close your inventory: what is left in the fields comes back. */
    @SubscribeEvent
    public static void closed(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getContainer() == p.inventoryMenu || !p.isAlive()) return;
        List<ItemStack> left = empty(p);
        if (left.isEmpty()) return;
        left.forEach(s -> GearAction.giveBack(p, s));
        send(p);
    }
}
