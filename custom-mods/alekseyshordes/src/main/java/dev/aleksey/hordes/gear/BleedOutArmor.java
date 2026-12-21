package dev.aleksey.hordes.gear;

import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.infection.Infection;
import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;

/**
 * Bleed-out (Triage's "downed" state) is gated by a full set of military armor. A full set of H3 gets
 * {@link GearTuning#BLEED_T3_TICKS}, H4 gets {@link GearTuning#BLEED_T4_TICKS}, H5 keeps Triage's full time.
 * Anything less dies straight away. Death goes through the Infection path, so the player rises as a Revenant.
 * Zombie targeting is untouched. Triage is reached by reflection and the gate fails soft if its API changes.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BleedOutArmor {
    private BleedOutArmor() {}

    private static final Logger LOG = LogUtils.getLogger();
    private static boolean tried, ok;
    private static Method bodyOf, downed, downedTicks, setDownedTicks;

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("triage")) return false;
        try {
            Class<?> body = Class.forName("com.claudemods.triage.body.Body");
            Class<?> health = Class.forName("com.claudemods.triage.body.BodyHealth");
            bodyOf = body.getMethod("of", Player.class);
            downed = health.getMethod("downed");
            downedTicks = health.getMethod("downedTicks");
            setDownedTicks = health.getMethod("setDownedTicks", int.class);
            ok = true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.warn("[alekseyshordes] Triage API changed; bleed-out armor gate is off.");
        }
        return ok;
    }

    /** Lowest H tier across the four armor slots, or 0 if any slot is not military armor. */
    public static int fullSetTier(ServerPlayer p) {
        int min = Integer.MAX_VALUE;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(p.getItemBySlot(slot).getItem() instanceof MilitaryArmorItem m)) return 0;
            min = Math.min(min, m.tier());
        }
        return min;
    }

    /** Bleed-out ticks allowed for a full-set tier. 0 means die now; BLEED_UNCAPPED means no cap. */
    public static int allowedTicks(int tier) {
        if (tier >= 5) return GearTuning.BLEED_UNCAPPED;
        if (tier == 4) return GearTuning.BLEED_T4_TICKS;
        if (tier == 3) return GearTuning.BLEED_T3_TICKS;
        return 0;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        if (!init()) return;
        try {
            Object health = bodyOf.invoke(null, p);
            if (!(boolean) downed.invoke(health)) return;
            int allowed = allowedTicks(fullSetTier(p));
            if (allowed == GearTuning.BLEED_UNCAPPED) return;
            if (allowed == 0) {
                // Same path as an infection death, so the body rises as a Revenant.
                p.getPersistentData().putBoolean(Infection.TURNED, true);
                p.hurt(p.damageSources().magic(), 10000f);
                p.getPersistentData().remove(Infection.TURNED);
                return;
            }
            int now = (int) downedTicks.invoke(health);
            if (now > allowed) setDownedTicks.invoke(health, allowed);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // leave Triage as it is
        }
    }
}
