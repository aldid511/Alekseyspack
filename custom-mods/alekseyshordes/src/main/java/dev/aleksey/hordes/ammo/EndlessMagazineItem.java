package dev.aleksey.hordes.ammo;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Endless Magazine: carried anywhere in the inventory, it puts every fired round back into the TaCZ gun in the main
 * hand. It only ever fills the gun, so it makes no ammo items for turrets. Emptying a gun by unloading it is a bigger
 * drop than firing and is left alone; that is why the last few rounds of a magazine, and guns that hold only one to
 * three rounds (launchers, double barrels), are not refilled.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public class EndlessMagazineItem extends Item {
    private static final String COUNT = "GunCurrentAmmoCount", GUN = "GunId";
    /** Most rounds a gun fires in one tick, and the smallest magazine that is refilled. */
    private static final int MAX_SHOTS = 3;

    private record Seen(int slot, String gun, int rounds) {}

    private static final Map<UUID, Seen> LAST = new HashMap<>();

    public EndlessMagazineItem(Properties props) { super(props); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack gun = p.getMainHandItem();
        var id = BuiltInRegistries.ITEM.getKey(gun.getItem());
        if (!id.getNamespace().equals("tacz") || !id.getPath().equals("modern_kinetic_gun")
                || !p.getInventory().contains(s -> s.is(ModRegistry.ENDLESS_MAGAZINE.get()))) {
            LAST.remove(p.getUUID());
            return;
        }
        CompoundTag tag = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        int slot = p.getInventory().selected, rounds = tag.getInt(COUNT);
        String name = tag.getString(GUN);
        Seen last = LAST.get(p.getUUID());
        if (last != null && last.slot() == slot && last.gun().equals(name) && last.rounds() > MAX_SHOTS
                && rounds < last.rounds() && last.rounds() - rounds <= MAX_SHOTS) {
            rounds = last.rounds();
            tag.putInt(COUNT, rounds);
            gun.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        LAST.put(p.getUUID(), new Seen(slot, name, rounds));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyshordes.endless_magazine").withStyle(ChatFormatting.GRAY));
    }
}
