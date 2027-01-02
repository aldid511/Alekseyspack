package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What you carry slows you down. Worn pieces, the rig, the backpack and every gun count; the hotbar and the main rows
 * are free, so building doesn't suffer. You can always walk.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Load {
    public enum Level { LIGHT, MEDIUM, HEAVY, OVERLOADED }

    private static final ResourceLocation SLOW = AlekseysSurvival.id("load"), CLOTHES = AlekseysSurvival.id("clothes");

    private Load() {}

    /** The same on both sides. */
    public static float kg(Player p) {
        float sum = 0;
        for (Place place : Place.values()) sum += Carry.kg(Worn.get(p, place));
        if (SurvivalConfig.GUNS_WEIGH.get()) for (ItemStack stack : p.getInventory().items) if (SurvivalHooks.get().gun(stack)) sum += Carry.kg(stack);
        return sum;
    }

    public static Level level(Player p) {
        float kg = kg(p);
        return kg >= SurvivalConfig.OVERLOADED_KG.get() ? Level.OVERLOADED : kg >= SurvivalConfig.HEAVY_KG.get() ? Level.HEAVY
                : kg >= SurvivalConfig.MEDIUM_KG.get() ? Level.MEDIUM : Level.LIGHT;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        boolean free = p.isCreative() || p.isSpectator();
        if (!free && p.isSprinting() && p.tickCount % 20 == 0 && level(p).ordinal() >= Level.HEAVY.ordinal())
            p.causeFoodExhaustion(SurvivalConfig.HEAVY_HUNGER.get().floatValue());
        if (p.tickCount % 10 != 0) return;
        Level level = free ? Level.LIGHT : level(p);
        speed(p, SLOW, switch (level) {
            case LIGHT -> 0;
            case MEDIUM -> -SurvivalConfig.MEDIUM_SLOW.get();
            default -> -SurvivalConfig.HEAVY_SLOW.get();
        });
        if (level == Level.OVERLOADED && p.isSprinting()) p.setSprinting(false);
        int percent = 0;
        for (Place place : Place.values()) if (Worn.get(p, place).getItem() instanceof WearItem w) percent += w.wear.speed;
        speed(p, CLOTHES, free ? 0 : percent / 100.0);
    }

    private static void speed(ServerPlayer p, ResourceLocation id, double amount) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        var now = speed.getModifier(id);
        if (now == null ? amount == 0 : now.amount() == amount) return;
        speed.removeModifier(id);
        if (amount != 0) speed.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
}
