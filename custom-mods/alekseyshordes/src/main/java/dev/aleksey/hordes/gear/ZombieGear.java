package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Zombies spawn in a mix of military and civilian gear. Each empty armor slot rolls once, once per zombie. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class ZombieGear {
    private ZombieGear() {}

    public static final String TAG = "hordes_geared";
    public static final double MILITARY_CHANCE = 0.25;
    public static final double CIVILIAN_CHANCE = 0.25;

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET};

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Zombie z)) return;
        if (z.getTags().contains(TAG)) return;
        z.addTag(TAG);
        var rnd = z.getRandom();
        for (EquipmentSlot slot : SLOTS) {
            if (!z.getItemBySlot(slot).isEmpty()) continue;
            double roll = rnd.nextDouble();
            ItemStack stack = ItemStack.EMPTY;
            if (roll < MILITARY_CHANCE) {
                stack = militaryFor(slot).getDefaultInstance();
            } else if (roll < MILITARY_CHANCE + CIVILIAN_CHANCE) {
                stack = civilianFor(slot).getDefaultInstance();
            }
            if (!stack.isEmpty()) z.setItemSlot(slot, stack);
        }
    }

    private static Item militaryFor(EquipmentSlot slot) {
        return MilitaryGear.piece(GearTuning.SPAWN_GEAR_TIER, typeOf(slot));
    }

    private static ArmorItem.Type typeOf(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> ArmorItem.Type.HELMET;
            case CHEST -> ArmorItem.Type.CHESTPLATE;
            case LEGS -> ArmorItem.Type.LEGGINGS;
            default -> ArmorItem.Type.BOOTS;
        };
    }

    private static Item civilianFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> Items.IRON_HELMET;
            case CHEST -> Items.IRON_CHESTPLATE;
            case LEGS -> Items.IRON_LEGGINGS;
            default -> Items.IRON_BOOTS;
        };
    }
}
