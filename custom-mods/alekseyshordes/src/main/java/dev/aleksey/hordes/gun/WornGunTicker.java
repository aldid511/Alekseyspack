package dev.aleksey.hordes.gun;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Per-shot wear for TaCZ guns. A shot is seen as a drop in the held gun's GunCurrentAmmoCount between ticks.
 * Each shot costs one durability point. A worn gun can jam: the round stays in the magazine, with a chance of up to
 * 15% at full wear. Reduced damage from wear is not done yet, because it needs TaCZ's damage hook.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class WornGunTicker {
    private WornGunTicker() {}

    private static final String AMMO = "GunCurrentAmmoCount";
    private record Seen(String gunId, int count) {}
    private static final Map<UUID, Seen> LAST = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack gun = sp.getMainHandItem();
        CustomData cd = gun.get(DataComponents.CUSTOM_DATA);
        if (cd == null || !gun.isDamageableItem()) {
            LAST.remove(sp.getUUID());
            return;
        }
        CompoundTag tag = cd.copyTag();
        if (!tag.contains(AMMO)) {
            LAST.remove(sp.getUUID());
            return;
        }
        String id = tag.getString("GunId");
        int now = tag.getInt(AMMO);
        Seen prev = LAST.get(sp.getUUID());
        if (prev != null && prev.gunId().equals(id) && now < prev.count()) {
            int shots = prev.count() - now;
            for (int i = 0; i < shots; i++) {
                float wear = gun.getDamageValue() / (float) GunDurability.MAX;
                gun.setDamageValue(gun.getDamageValue() + 1);
                if (sp.getRandom().nextFloat() < wear * 0.15f) {
                    now++; // jam: the round is not spent
                    sp.displayClientMessage(Component.literal("Jam!"), true);
                }
            }
            final int count = now;
            gun.update(DataComponents.CUSTOM_DATA, CustomData.EMPTY, c -> c.update(t -> t.putInt(AMMO, count)));
        }
        LAST.put(sp.getUUID(), new Seen(id, now));
    }
}
