package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.gear.GearDamage;
import dev.aleksey.hordes.gear.ZombieMatrix;
import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.Lure;
import dev.aleksey.hordes.sleep.Sleepers;
import dev.aleksey.hordes.swarm.Swarm;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Melee against zombies: tools and weapons hit by family and H tier, a hit from behind on a zombie that has not
 * noticed anyone is a quiet kill, each family has its own noise, and damage depends on the part aimed at ({@link Aim}). Numbers are in balancing.md, "Melee".
 * Only damage to zombies changes; everything else keeps the item's own damage.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Melee {
    /** A silent quiet kill with a knife; a shot or swing with nothing in hand. */
    private static final int KNIFE_KILL_NOISE = 3, OTHER_NOISE = 8;
    private static final float QUIET_MULT = 3f;
    /** Share of a zombie's armor that still counts against the family; blades instead lose damage against armor. */
    private static final float PICK_ARMOR = 0.25f, HEAVY_ARMOR = 0.5f, BLADE_VS_ARMOR = 0.75f;
    /** Hoes are spears: a slower swing than vanilla's, or their damage would be far too much. */
    private static final double SPEAR_SPEED = 1.2;
    private static final String SILENT = "ah_quiet_kill";

    private Melee() {}

    public static Family family(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Family f : Family.values()) if (stack.is(f.tag)) return f;
        Item item = stack.getItem();
        if (item instanceof WeaponItem w) return w.weapon.family;
        if (item instanceof SwordItem) return Family.BLADE;
        if (item instanceof AxeItem || item instanceof MaceItem) return Family.HEAVY;
        if (item instanceof HoeItem || item instanceof TridentItem) return Family.SPEAR;
        if (item instanceof DiggerItem) return Family.CLUB;
        return null;
    }

    /** Wood, stone and gold are H0, iron H1, diamond (and modded steel) H3, netherite H5. */
    public static int tier(ItemStack stack) {
        if (stack.getItem() instanceof WeaponItem w) return w.weapon.tier;
        if (!(stack.getItem() instanceof TieredItem t)) return 1;
        float bonus = t.getTier().getAttackDamageBonus();
        return bonus < 2 ? 0 : bonus < 3 ? 1 : bonus < 4 ? 3 : 5;
    }

    /** What the item itself would hit for, with the player's own 1. */
    public static float itemDamage(ItemStack stack) {
        double[] sum = {1};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) sum[0] += modifier.amount();
        });
        return (float) sum[0];
    }

    /** A kill nobody heard the victim make: it must not groan or wake its neighbours (Sleepers). */
    public static boolean silentKill(net.minecraft.world.entity.Entity mob) {
        return mob.getPersistentData().getBoolean(SILENT);
    }

    /** Runs before Sleepers, which would wake a sleeper (with a groan) on any hit. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Zombie z) || z.level().isClientSide()) return;
        var source = event.getSource();
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player player)) return;
        ItemStack weapon = player.getMainHandItem();
        Family family = family(weapon);
        Aim.Part part = Aim.part(player, z);
        float share = (float) part.share();
        if (MeleeConfig.SHOW_HIT.get()) show(player, part);
        if (family == null) {
            event.setAmount(event.getAmount() * share);
            return;
        }
        int tier = tier(weapon);
        // scale rather than set, so swing charge, combos and enchantments still count; never weaker than the item itself
        float amount = event.getAmount() * Math.max(1f, family.damage(tier) / itemDamage(weapon)) * share;
        int zombieClass = ZombieMatrix.zombieClass(z);

        if (!z.getTags().contains(HordeDirector.TAG) && Swarm.unaware(z) && Sleepers.behind(z, player)) {
            boolean tough = zombieClass == ZombieMatrix.BRUTE || z instanceof BlightedZombie b && (b.kind() == BlightedKind.CAPTAIN || b.kind().brute());
            boolean outright = family == Family.KNIFE && !tough && (zombieClass == ZombieMatrix.UNARMORED || tier >= GearDamage.mobTier(z));
            amount = outright ? Math.max(amount, (z.getHealth() + z.getAbsorptionAmount()) * 5) : amount * QUIET_MULT;
            // a stab from behind goes in between the plates
            armorCounts(event, 0f);
            var resistance = z.getEffect(MobEffects.DAMAGE_RESISTANCE);
            float dealt = resistance == null ? amount : amount * Math.max(0f, 1f - 0.2f * (resistance.getAmplifier() + 1));
            if (dealt >= z.getHealth() + z.getAbsorptionAmount()) {
                z.getPersistentData().putBoolean(SILENT, true);
                z.setSilent(true);
            }
        } else if (family == Family.BLADE && zombieClass != ZombieMatrix.UNARMORED) {
            amount *= BLADE_VS_ARMOR;
        } else if (family == Family.HEAVY) {
            armorCounts(event, HEAVY_ARMOR);
        } else if (weapon.getItem() instanceof PickaxeItem) {
            armorCounts(event, PICK_ARMOR);
        }
        event.setAmount(amount);
    }

    /** The parts one swing hit, so that a second zombie in the arc does not hide the first. */
    private static final java.util.Map<Player, java.util.EnumSet<Aim.Part>> SWING = new java.util.WeakHashMap<>();
    private static final java.util.Map<Player, Long> SWUNG = new java.util.WeakHashMap<>();

    private static void show(Player player, Aim.Part part) {
        long now = player.level().getGameTime();
        var parts = SWING.computeIfAbsent(player, p -> java.util.EnumSet.noneOf(Aim.Part.class));
        if (!Long.valueOf(now).equals(SWUNG.put(player, now))) parts.clear();
        parts.add(part);
        var text = Component.empty();
        for (Aim.Part p : parts) {
            if (!text.getSiblings().isEmpty()) text.append(", ");
            text.append(Component.translatable(p.key()));
        }
        player.displayClientMessage(text, true);
    }

    private static void armorCounts(LivingIncomingDamageEvent event, float share) {
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, absorbed) -> absorbed * share);
    }

    /** The sound of the hit: world zombies come to it, sleepers in earshot wake. */
    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Zombie z) || !(z.level() instanceof ServerLevel level)) return;
        var source = event.getSource();
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player player)) return;
        Family family = family(player.getMainHandItem());
        boolean quiet = family == Family.KNIFE && silentKill(z);
        int radius = quiet ? KNIFE_KILL_NOISE : family == null ? OTHER_NOISE : family.get().noise().get();
        Lure.noise(level, z.position(), radius);
        Sleepers.noise(level, z.position(), radius, player);
    }

    @SubscribeEvent
    public static void onAttributes(ItemAttributeModifierEvent event) {
        Item item = event.getItemStack().getItem();
        boolean ours = item instanceof WeaponItem && MeleeConfig.SPEC.isLoaded();
        if (ours || item instanceof HoeItem) {
            double speed = ours ? ((WeaponItem) item).weapon.get().speed().get() : SPEAR_SPEED;
            event.replaceModifier(Attributes.ATTACK_SPEED,
                    new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed - 4, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Family family = family(stack);
        if (family == null) return;
        event.getToolTip().add(Component.translatable("tooltip.alekseyshordes.melee",
                Component.translatable("tooltip.alekseyshordes.melee." + family.id()),
                Math.max(family.damage(tier(stack)), Math.round(itemDamage(stack))), family.get().noise().get())
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        boolean ours = stack.getItem() instanceof WeaponItem;
        double stun = ours ? ((WeaponItem) stack.getItem()).weapon.get().stun().get() : 1;
        event.getToolTip().add(Component.translatable("tooltip.alekseyshordes.melee.stun", seconds(stun * family.get().stun().get()), seconds(stun * family.get().heldStun().get()))
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        if (ours && ((WeaponItem) stack.getItem()).weapon.twoHanded()) event.getToolTip().add(Component.translatable("tooltip.alekseyshordes.melee.two_hands").withStyle(net.minecraft.ChatFormatting.GRAY));
        if (stack.is(Weapon.CROWBAR.item())) event.getToolTip().add(Component.translatable("tooltip.alekseyshordes.melee.pry").withStyle(net.minecraft.ChatFormatting.GRAY));
        event.getToolTip().add(Component.translatable("tooltip.alekseyshordes.melee.held").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    private static String seconds(double ticks) {
        return String.format(java.util.Locale.ROOT, "%.1f", ticks / 20);
    }
}
