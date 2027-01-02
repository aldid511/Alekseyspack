package dev.aleksey.survival.body;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.gear.Protection;
import dev.aleksey.survival.gear.WearItem;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Where a hit lands and what it leaves behind. Runs after every other mod has had its say on the damage: armor, tiers
 * and pierce are already in the number. The part takes all of it, the hearts take less while a limb softens the blow.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Hits {
    public static final TagKey<EntityType<?>> HEAVY_HITTERS = tag("heavy_hitters"), INFECTS = tag("infects"), INFECTS_A_LITTLE = tag("infects_a_little");

    private Hits() {}

    private static TagKey<EntityType<?>> tag(String id) { return TagKey.create(Registries.ENTITY_TYPE, AlekseysSurvival.id(id)); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Body.tracks(p) || event.getNewDamage() <= 0f) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Body body = Body.of(p);
        body.sinceHit = 0;
        if (source.getEntity() instanceof LivingEntity && source.getEntity() != p) body.sinceFight = 0;
        if (body.down()) return; // on the ground only the hearts count
        float damage = event.getNewDamage();
        if (source.is(DamageTypeTags.IS_FALL)) {
            fall(p, body, damage);
        } else if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            for (BodyPart part : BodyPart.values()) {
                hurt(p, body, part, damage * part.hitShare / 60f * Protection.damage(p, part, source.getEntity(), true));
                Protection.wear(p, part);
            }
            Injuries.blast(p, body, damage);
        } else if (source.getDirectEntity() != null || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.FALLING_ANVIL)) {
            BodyPart part = source.getDirectEntity() == null ? BodyPart.HEAD : place(p, source);
            body.lastHit = part;
            boolean soft = part.limb() && !body.lost(part);
            damage *= Protection.damage(p, part, source.getEntity(), source.getDirectEntity() != source.getEntity());
            hurt(p, body, part, damage);
            wound(p, body, part, source.getEntity(), damage);
            Protection.wear(p, part);
            event.setNewDamage(soft ? damage * SurvivalConfig.LIMB_SHARE.get().floatValue() : damage);
        }
        // fire, hunger, drowning, poison and magic only cost hearts
    }

    private static void hurt(ServerPlayer p, Body body, BodyPart part, float damage) {
        if (body.damage(part, damage)) say(p, Component.translatable("message.alekseyssurvival.lost." + part.id), ChatFormatting.RED);
    }

    private static void say(ServerPlayer p, Component text, ChatFormatting color) { p.displayClientMessage(text.copy().withStyle(color), true); }

    /** Both legs share a fall; from a few blocks up, one of them can break. */
    private static void fall(ServerPlayer p, Body body, float damage) {
        RandomSource rnd = p.getRandom();
        BodyPart worse = rnd.nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        hurt(p, body, BodyPart.LEFT_LEG, damage * 0.5f);
        hurt(p, body, BodyPart.RIGHT_LEG, damage * 0.5f);
        double over = p.fallDistance - SurvivalConfig.FALL_FROM.get();
        if (over < 0) return;
        double chance = SurvivalConfig.FALL_CHANCE.get() + over * SurvivalConfig.FALL_PER_BLOCK.get();
        if (!p.getItemBySlot(EquipmentSlot.FEET).isEmpty()) chance *= SurvivalConfig.FALL_BOOTS.get();
        if (rnd.nextDouble() >= chance) return;
        if (!body.part(worse).broken()) say(p, Component.translatable("message.alekseyssurvival.broken_leg"), ChatFormatting.RED);
        body.breakBone(worse);
        if (over >= 5 && rnd.nextFloat() < 0.3f) body.bleed(worse, Body.HEAVY);
    }

    /** Projectiles hit what they fly into; everything else hits by chance, more often the middle. */
    static BodyPart place(ServerPlayer p, DamageSource source) {
        Entity direct = source.getDirectEntity();
        RandomSource rnd = p.getRandom();
        if (direct != null && direct != source.getEntity()) {
            AABB box = p.getBoundingBox();
            Vec3 from = direct.position(), step = direct.getDeltaMovement();
            Vec3 at = box.clip(from.subtract(step), from.add(step)).orElse(from);
            double height = Mth.clamp((at.y - box.minY) / box.getYsize(), 0, 1);
            double angle = Math.toRadians(p.yBodyRot);
            double side = (at.x - p.getX()) * Math.cos(angle) + (at.z - p.getZ()) * Math.sin(angle); // + = left
            if (height > 0.78) return BodyPart.HEAD;
            if (height < 0.38) return side > 0 ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
            if (Math.abs(side) > 0.2) return side > 0 ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM;
            return height > 0.55 ? BodyPart.CHEST : BodyPart.STOMACH;
        }
        int roll = rnd.nextInt(100);
        for (BodyPart part : BodyPart.values()) if ((roll -= part.hitShare) < 0) return part;
        return BodyPart.CHEST;
    }

    /** Bleeding, infection and the heavy injuries, if the hit got through what the part wears. */
    private static void wound(ServerPlayer p, Body body, BodyPart part, @Nullable Entity attacker, float damage) {
        RandomSource rnd = p.getRandom();
        if (!(attacker instanceof LivingEntity) || rnd.nextDouble() >= through(p.getItemBySlot(part.cover), attacker) * Protection.wounds(p, part, attacker)) return;
        EntityType<?> type = attacker.getType();
        boolean heavyHitter = type.is(HEAVY_HITTERS);
        double less = attacker.getTags().contains("low_bleed") || attacker.getTags().contains("den_skyscraper")
                || attacker.getTags().contains("den_sleeper") ? SurvivalConfig.LOW_BLEED.get() : 1;
        double heavy = heavyHitter ? SurvivalConfig.HEAVY_ZOMBIE_CHANCE.get() : damage >= SurvivalConfig.HEAVY_FROM.get() ? SurvivalConfig.HEAVY_CHANCE.get() : 0;
        int level = rnd.nextDouble() < heavy * less ? Body.HEAVY : rnd.nextDouble() < SurvivalConfig.LIGHT_CHANCE.get() * less ? Body.LIGHT : Body.NONE;
        if (level > body.part(part).bleed()) {
            body.bleed(part, level);
            say(p, Component.translatable("message.alekseyssurvival.bleed_" + (level == Body.HEAVY ? "heavy" : "light"), part.title()),
                    level == Body.HEAVY ? ChatFormatting.RED : ChatFormatting.GOLD);
        }
        Injuries.heavyHit(p, body, part, attacker, damage, less);
        if (type.is(INFECTS)) Infection.fromHit(p, SurvivalConfig.INFECT_BLIGHTED.get().floatValue());
        else if (type.is(INFECTS_A_LITTLE)) Infection.fromHit(p, SurvivalConfig.INFECT_REGULAR.get().floatValue());
    }

    /** Chance that a hit gets through this piece: always on bare skin, seldom through power armor of the attacker's tier. */
    static double through(ItemStack worn, @Nullable Entity attacker) {
        if (worn.isEmpty() || worn.getItem() instanceof WearItem) return 1; // ours: Protection
        int tier = SurvivalHooks.get().armorTier(worn);
        if (tier < 0) return SurvivalConfig.ORDINARY_ARMOR.get();
        int behind = Math.max(0, SurvivalHooks.get().attackerTier(attacker) - tier);
        return Math.min(1, SurvivalConfig.OWN_TIER.get() * (1 << Math.min(behind, 8)));
    }

    /** A hit you land also counts as fighting. */
    @SubscribeEvent
    public static void onHitGiven(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && event.getEntity() != p) Body.of(p).sinceFight = 0;
    }
}
