package dev.aleksey.hordes.stress;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Vodka and cigarettes: use for a moment, lose stress. Vodka also makes you woozy, cigarettes cost a little health (null = no side effect). */
public class StressItem extends Item {
    private final float relief;
    private final int useTicks;
    private final UseAnim anim;
    private final MobEffectInstance sideEffect;

    public StressItem(Properties props, float relief, int useTicks, UseAnim anim, MobEffectInstance sideEffect) {
        super(props);
        this.relief = relief;
        this.useTicks = useTicks;
        this.anim = anim;
        this.sideEffect = sideEffect;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return useTicks; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return anim; }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player,
                                                                      net.minecraft.world.InteractionHand hand) {
        return net.minecraft.world.item.ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer p) {
            Stress.add(p, -relief);
            if (sideEffect != null) p.addEffect(new MobEffectInstance(sideEffect));
            if (!p.isCreative()) stack.shrink(1);
        }
        return stack;
    }
}
