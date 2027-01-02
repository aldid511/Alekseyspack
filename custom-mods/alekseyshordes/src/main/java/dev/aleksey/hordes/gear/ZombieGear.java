package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.WorldSpawner;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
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
    /** World zombies: chance per slot and H tier, for each of the two kinds of gear. */
    private static final double WORLD_CHANCE_PER_TIER = 0.03;

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET};

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Zombie z)) return;
        if (z.getTags().contains(TAG)) return;
        z.addTag(TAG);
        var rnd = z.getRandom();
        double military = MILITARY_CHANCE, civilian = CIVILIAN_CHANCE;
        int gearTier = GearTuning.SPAWN_GEAR_TIER;
        if (z instanceof BlightedZombie b && (b.kind().world() || z.getTags().contains(WorldSpawner.TAG) || z.getTags().contains(dev.aleksey.hordes.hotzone.HotZoneFight.TAG))) {
            // World zombies: bare until the first horde night, later a little armor, at best of the tier before theirs. It drops, so more would
            // hand out the armor a player is meant to craft.
            civilian = WORLD_CHANCE_PER_TIER * b.worldTier();
            military = b.worldTier() > 1 ? civilian : 0;
            gearTier = Math.max(1, b.worldTier() - 1);
        }
        int points = 0;
        for (EquipmentSlot slot : SLOTS) {
            if (!z.getItemBySlot(slot).isEmpty()) continue;
            double roll = rnd.nextDouble();
            ItemStack stack = ItemStack.EMPTY;
            if (roll < military) {
                stack = MilitaryGear.piece(slot, gearTier);
                points += GearTuning.ZOMBIE_ARMOR[EquipmentSlot.HEAD.getIndex() - slot.getIndex()];
            } else if (roll < military + civilian) {
                stack = civilianFor(slot).getDefaultInstance();
                z.setDropChance(slot, 0); // only makes it tougher: what people wore is on its body (survival/BodyHooks)
            }
            if (!stack.isEmpty()) z.setItemSlot(slot, stack);
        }
        // our gear has no armor points of its own: on a player it protects by body part
        var armor = z.getAttribute(Attributes.ARMOR);
        if (points > 0 && armor != null) armor.addPermanentModifier(new AttributeModifier(AlekseysHordes.id("gear"), points, AttributeModifier.Operation.ADD_VALUE));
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
