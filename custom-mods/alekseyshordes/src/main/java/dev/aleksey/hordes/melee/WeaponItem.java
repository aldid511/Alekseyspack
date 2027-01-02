package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** One of our melee weapons ({@link Weapon}). */
public final class WeaponItem extends Item {
    /** Doors, bars and boards a crowbar takes out quickly. */
    private static final TagKey<Block> PRYABLE = TagKey.create(Registries.BLOCK, AlekseysHordes.id("pryable"));

    public final Weapon weapon;

    WeaponItem(Weapon weapon) {
        super(properties(weapon));
        this.weapon = weapon;
    }

    private static Properties properties(Weapon w) {
        Properties p = new Properties().durability(w.durability).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, w.plainDamage() - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, w.speed - 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build());
        if (w == Weapon.FIRE_AXE) p.component(DataComponents.TOOL, new Tool(List.of(Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_AXE, 6f)), 1f, 1));
        if (w == Weapon.CROWBAR) p.component(DataComponents.TOOL, new Tool(List.of(Tool.Rule.minesAndDrops(PRYABLE, 8f)), 1f, 1));
        return p;
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative() || weapon == Weapon.FIRE_AXE || weapon == Weapon.CROWBAR;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { return true; }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
    }

    @Override
    public int getEnchantmentValue() { return 12; }

    /** On an anvil: planks for the wooden ones, iron for the rest. */
    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        boolean wood = weapon == Weapon.BASEBALL_BAT || weapon == Weapon.NAIL_BAT || weapon == Weapon.SHARPENED_POLE;
        return wood ? repair.is(ItemTags.PLANKS) : repair.is(net.neoforged.neoforge.common.Tags.Items.INGOTS_IRON);
    }
}
