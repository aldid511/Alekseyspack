package dev.aleksey.hordes.food;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** Cooked meals with a job: mining, holding the walls, or raiding. The tooltip (lang key + ".tip") says which. */
public class MealItem extends Item {
    private static final int MINUTE = 20 * 60;

    public MealItem(Properties props) { super(props); }

    private static FoodProperties.Builder food(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible();
    }

    private static FoodProperties.Builder with(FoodProperties.Builder b, Holder<MobEffect> effect, int minutes, int level) {
        return b.effect(() -> new MobEffectInstance(effect, minutes * MINUTE, level - 1), 1.0f);
    }

    public static Properties minersStew() {
        var b = food(10, 0.8f).usingConvertsTo(Items.BOWL);
        with(b, MobEffects.DIG_SPEED, 8, 1);
        with(b, MobEffects.NIGHT_VISION, 8, 1);
        return new Properties().stacksTo(16).food(b.build());
    }

    public static Properties sentryRations() {
        var b = food(9, 0.8f);
        with(b, MobEffects.DAMAGE_RESISTANCE, 10, 1);
        with(b, MobEffects.REGENERATION, 10, 1);
        return new Properties().stacksTo(16).food(b.build());
    }

    public static Properties fieldKitMeal() {
        var b = food(12, 1.2f).fast();
        with(b, MobEffects.MOVEMENT_SPEED, 6, 1);
        b.effect(() -> new MobEffectInstance(MobEffects.SATURATION, 20, 0), 1.0f);
        return new Properties().stacksTo(16).food(b.build());
    }

    /** Late game: everything at once and for longer, but it takes the output of several farms. */
    public static Properties siegeFeast() {
        var b = food(20, 1.2f).usingConvertsTo(Items.BOWL);
        with(b, MobEffects.DAMAGE_RESISTANCE, 20, 1);
        with(b, MobEffects.REGENERATION, 20, 1);
        with(b, MobEffects.DIG_SPEED, 20, 2);
        with(b, MobEffects.MOVEMENT_SPEED, 20, 1);
        return new Properties().stacksTo(4).food(b.build());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
    }
}
