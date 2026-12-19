package dev.aleksey.hordes.gun;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right-click with the kit while a worn gun is in your other hand. Restores 40% of the gun's durability. */
public class GunRepairKitItem extends Item {
    public GunRepairKitItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack kit = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(kit);
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack gun = player.getItemInHand(other);
        if (GunDurability.repair(gun, GunDurability.MAX * 2 / 5)) {
            if (!player.getAbilities().instabuild) kit.shrink(1);
            player.displayClientMessage(Component.literal("Gun repaired."), true);
            return InteractionResultHolder.consume(kit);
        }
        player.displayClientMessage(Component.literal("Hold a worn gun in your other hand."), true);
        return InteractionResultHolder.fail(kit);
    }
}
