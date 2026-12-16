package dev.aleksey.hordes.mob;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Cement dust from the Gravewarden's pallets. Does nothing by itself on the server; the client
 * draws thick grey fog while it is active (see client.DustFog).
 */
public class DustEffect extends MobEffect {
    public DustEffect() {
        super(MobEffectCategory.HARMFUL, 0xA8A598);
    }
}
