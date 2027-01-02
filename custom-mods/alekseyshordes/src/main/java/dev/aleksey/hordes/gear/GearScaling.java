package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Gun damage scaled by gun tier against lower-tier horde mobs. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class GearScaling {
    private GearScaling() {}

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        var attacker = event.getSource().getEntity();
        if (attacker instanceof Player player && event.getEntity() instanceof Zombie zombie) {
            int gunTier = gunTier(player.getMainHandItem());
            if (gunTier < 0) return;
            int mobTier = GearDamage.mobTier(zombie);
            if (gunTier > mobTier) {
                event.setAmount(event.getAmount()
                        * (float) (1.0 + GearTuning.GUN_BONUS_PER_TIER * (gunTier - mobTier)));
            }
        }
    }

    /** True for every gun but the ones in GearTuning.SMALL_GUNS. */
    public static boolean longGun(ItemStack stack) {
        if (gunTier(stack) < 0) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || !GearTuning.SMALL_GUNS.contains(data.copyTag().getString("GunId"));
    }

    /** Tier of a TaCZ gun stack from its GunId, or -1 if the stack is not a gun. */
    public static int gunTier(ItemStack stack) {
        var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!key.equals(net.minecraft.resources.ResourceLocation.parse("tacz:modern_kinetic_gun"))) return -1;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return GearTuning.DEFAULT_GUN_TIER;
        String id = data.copyTag().getString("GunId");
        return GearTuning.GUN_TIERS.getOrDefault(id, GearTuning.DEFAULT_GUN_TIER);
    }
}
