package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Dying in your clothes: our own places drop with the rest, early enough for a Revenant to pick them up. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class GearEvents {
    private GearEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        for (ItemStack left : PocketCraft.empty(p)) event.getDrops().add(new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), left));
        for (Place place : Place.values()) {
            ItemStack piece = place.vanilla == null ? Worn.get(p, place) : ItemStack.EMPTY;
            if (piece.isEmpty()) continue;
            Worn.setRaw(p, place, ItemStack.EMPTY);
            event.getDrops().add(new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), piece));
        }
    }
}
