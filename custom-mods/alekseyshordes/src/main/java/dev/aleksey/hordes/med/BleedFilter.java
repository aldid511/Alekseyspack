package dev.aleksey.hordes.med;

import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.slf4j.Logger;

/**
 * Den mobs hit hard, and Triage rolls a bleed per damage point (capped at 60% per hit), so every
 * den hit would open a wound. This keeps only a fraction of the NEW bleeds that a tagged attacker
 * causes. Triage is unchanged: we snapshot each body part's bleed before its damage handler runs and
 * put it back afterwards when the hit comes from a "low bleed" attacker and the roll says so.
 *
 * <p>Low-bleed attackers: any entity with the scoreboard tag {@code low_bleed}, or a den mob
 * ({@code den_skyscraper} / {@code den_sleeper}). Tag more mobs with {@code /tag @e add low_bleed}.
 * Fails soft: if Triage's classes change, nothing happens.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BleedFilter {
    private static final Logger LOG = LogUtils.getLogger();
    /** Share of new bleeds from a low-bleed attacker that are kept (Triage alone keeps up to 60%). */
    static final float KEEP = 0.2F;

    private static final Map<ServerPlayer, int[][]> BEFORE = new WeakHashMap<>();
    private static boolean tried, ok;
    private static Object[] parts;
    private static Method bodyOf, partOf, sync;
    private static Field bleed, bleedTicks;

    private BleedFilter() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("triage")) return false;
        try {
            Class<?> body = Class.forName("com.claudemods.triage.body.Body");
            Class<?> health = Class.forName("com.claudemods.triage.body.BodyHealth");
            Class<?> part = Class.forName("com.claudemods.triage.body.BodyPart");
            Class<?> state = Class.forName("com.claudemods.triage.body.PartState");
            bodyOf = body.getMethod("of", net.minecraft.world.entity.player.Player.class);
            partOf = health.getMethod("part", part);
            sync = body.getMethod("sync", ServerPlayer.class);
            bleed = state.getField("bleed");
            bleedTicks = state.getField("bleedTicks");
            parts = (Object[]) part.getField("VALUES").get(null);
            ok = true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.warn("[alekseyshordes] Triage API changed; den bleed filter is off.");
        }
        return ok;
    }

    private static boolean lowBleed(Entity attacker) {
        return attacker != null && (attacker.getTags().contains("low_bleed")
                || attacker.getTags().contains("den_skyscraper") || attacker.getTags().contains("den_sleeper"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !lowBleed(event.getSource().getEntity()) || !init()) return;
        try {
            Object body = bodyOf.invoke(null, player);
            int[][] snap = new int[parts.length][2];
            for (int i = 0; i < parts.length; i++) {
                Object s = partOf.invoke(body, parts[i]);
                snap[i][0] = bleed.getInt(s);
                snap[i][1] = bleedTicks.getInt(s);
            }
            BEFORE.put(player, snap);
        } catch (ReflectiveOperationException | RuntimeException e) {
            BEFORE.remove(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int[][] snap = BEFORE.remove(player);
        if (snap == null) return;
        try {
            Object body = bodyOf.invoke(null, player);
            boolean changed = false;
            for (int i = 0; i < parts.length; i++) {
                Object s = partOf.invoke(body, parts[i]);
                int now = bleed.getInt(s);
                // Only a bleed that this hit opened or made worse is eligible to be dropped.
                if (now > snap[i][0] && player.getRandom().nextFloat() >= KEEP) {
                    bleed.setInt(s, snap[i][0]);
                    bleedTicks.setInt(s, snap[i][1]);
                    changed = true;
                }
            }
            if (changed) sync.invoke(null, player);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // leave Triage's result as it is
        }
    }
}
