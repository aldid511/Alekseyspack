package dev.aleksey.hordes.infection;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Zombie infection: a slow sting that never kills by itself; when it runs out uncured the victim turns (see Infection). */
public class InfectionEffect extends MobEffect {
    public InfectionEffect() {
        super(MobEffectCategory.HARMFUL, 0x6B8E23);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 100 == 0; }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.getHealth() > 4f) entity.hurt(entity.damageSources().magic(), 1f);
        return true;
    }
}
