package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Our own melee swings, on the server. Press the attack button to draw back, let go to swing: at once for a quick
 * swing, after the family's hold time for a stronger one. The blow lands a few ticks later on everyone in the arc
 * ({@link Reach}); what it does to a zombie is {@link Melee} (part, tier, from behind) and {@link Stun}.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Swings {
    /** Ticks the two sides may disagree by. */
    private static final int SLACK = 3;

    private static final class State {
        long pressed = -1, ready, lands = -1;
        boolean held;
        Item weapon;
    }

    public record Hit(LivingEntity target, float before, float after, int stun) {}

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private Swings() {}

    /** Ticks from one swing to the next. */
    public static int pause(Player player) { return Math.max(1, Mth.ceil(player.getCurrentItemAttackStrengthDelay())); }

    static void button(ServerPlayer p, int what) {
        State st = STATES.computeIfAbsent(p, k -> new State());
        ItemStack stack = p.getMainHandItem();
        Family family = Melee.family(stack);
        long now = p.level().getGameTime();
        if (what == SwingPayload.PRESS) {
            if (family == null || !able(p, stack)) {
                st.pressed = -1;
                if (family != null) PacketDistributor.sendToPlayer(p, new SwingPayload.Show(p.getId(), SwingPayload.CANCEL));
                return;
            }
            st.pressed = Math.max(now, st.ready);
            st.weapon = stack.getItem();
            tell(p, what);
        } else if (what == SwingPayload.QUICK || what == SwingPayload.HELD) {
            long pressed = st.pressed;
            st.pressed = -1;
            if (pressed < 0 || family == null || st.weapon != stack.getItem() || now + SLACK < pressed || st.lands >= 0 || !able(p, stack)) {
                tell(p, SwingPayload.CANCEL);
                return;
            }
            st.held = what == SwingPayload.HELD && now - pressed + SLACK >= family.get().hold().get();
            st.lands = now + family.get().windup().get();
            st.ready = now + pause(p);
            p.resetAttackStrengthTicker();
            tell(p, st.held ? SwingPayload.HELD : SwingPayload.QUICK);
        } else {
            st.pressed = -1;
            tell(p, SwingPayload.CANCEL);
        }
    }

    private static void tell(ServerPlayer p, int what) { PacketDistributor.sendToPlayersTrackingEntity(p, new SwingPayload.Show(p.getId(), what)); }

    private static boolean able(ServerPlayer p, ItemStack stack) {
        if (p.isSpectator() || !p.isAlive()) return false;
        if (!Body.tracks(p)) return true;
        Body body = Body.of(p);
        if (body.down()) return false;
        if (stack.getItem() instanceof WeaponItem w && w.weapon.twoHanded() && (body.lost(BodyPart.LEFT_ARM) || body.lost(BodyPart.RIGHT_ARM))) {
            p.displayClientMessage(Component.translatable("message.alekseyshordes.melee.two_hands").withStyle(ChatFormatting.RED), true);
            return false;
        }
        return true;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State st = STATES.get(p);
        if (st == null || st.lands < 0 || p.level().getGameTime() < st.lands) return;
        st.lands = -1;
        ItemStack stack = p.getMainHandItem();
        Family family = Melee.family(stack);
        if (family != null && st.weapon == stack.getItem() && able(p, stack)) land(p, stack, family, st.held);
    }

    /** The blow itself. */
    public static List<Hit> land(ServerPlayer p, ItemStack stack, Family family, boolean held) {
        ServerLevel level = p.serverLevel();
        List<Hit> hits = new ArrayList<>();
        boolean fake = p instanceof FakePlayer;   // its attributes never follow what it holds
        float power = (fake ? Melee.itemDamage(stack) : (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE)) * (held ? MeleeConfig.HELD_DAMAGE.get().floatValue() : 1f);
        double stunTimes = stack.getItem() instanceof WeaponItem w ? w.weapon.get().stun().get() : 1;
        int stun = (int) Math.round(stunTimes * (held ? family.get().heldStun() : family.get().stun()).get());
        var source = p.damageSources().playerAttack(p);
        sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, held ? 0.8f : 0.5f, family == Family.HEAVY ? 0.6f : family == Family.KNIFE ? 1.5f : 1f);
        for (LivingEntity target : Reach.targets(p, stack, family)) {
            if (!CommonHooks.onPlayerAttackTarget(p, target) || target.skipAttackInteraction(p)) continue;
            float before = target.getHealth();
            if (!target.hurt(source, EnchantmentHelper.modifyDamage(level, stack, target, source, power))) continue;
            double push = family.get().push().get() + (held ? MeleeConfig.HELD_PUSH.get() : 0);
            push += EnchantmentHelper.modifyKnockback(level, stack, target, source, (float) p.getAttributeValue(Attributes.ATTACK_KNOCKBACK)) * 0.5;
            float yaw = p.getYHeadRot() * Mth.DEG_TO_RAD;
            if (push > 0) target.knockback(push, Mth.sin(yaw), -Mth.cos(yaw));
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            p.setLastHurtMob(target);
            hits.add(new Hit(target, before, Math.max(0, target.getHealth()), Stun.apply(target, stun, held)));
        }
        if (hits.isEmpty()) return hits;
        sound(p, switch (family) {
            case KNIFE, SPEAR -> SoundEvents.PLAYER_ATTACK_STRONG;
            case BLADE -> SoundEvents.PLAYER_ATTACK_CRIT;
            case CLUB, HEAVY -> SoundEvents.PLAYER_ATTACK_KNOCKBACK;
        }, 1f, held ? 0.8f : 1f);
        // one swing wears the weapon once, however many it hit
        LivingEntity first = hits.getFirst().target();
        if (!p.isCreative() && !fake && stack.hurtEnemy(first, p)) stack.postHurtEnemy(first, p);
        p.causeFoodExhaustion(MeleeConfig.HUNGER.get().floatValue() * (held ? 2 : 1));
        return hits;
    }

    private static void sound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
