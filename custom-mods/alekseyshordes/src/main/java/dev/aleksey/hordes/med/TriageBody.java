package dev.aleksey.hordes.med;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * One player's Triage body, read and treated by reflection (same reason as {@link TriageBridge}: no compile
 * dependency, nothing of Triage's is shipped or patched). {@link #of} is null when Triage is missing, its API moved,
 * or it isn't tracking the player (creative). Call {@link #commit} after changing anything.
 */
public final class TriageBody {
    private static final Logger LOG = LogUtils.getLogger();
    public static final int LIGHT = 1, HEAVY = 2;

    private static boolean tried, ok;
    private static Object[] parts;
    private static Object fever, sepsis;
    private static Method bodyOf, tracks, sync, mirror, applyEffects, partOf, setDirty, has, cure;
    private static Method bloodLoss, addBloodLoss, painTicks, setPainTicks;
    private static Method stopBleeding, heal, dress, mend, disinfect;
    private static Field health, max, bleed, breaks, cracked, infection, tourniquet;

    private final ServerPlayer player;
    private final Object body;
    private final List<Object> states = new ArrayList<>();

    private TriageBody(ServerPlayer player, Object body) throws ReflectiveOperationException {
        this.player = player;
        this.body = body;
        for (Object p : parts) states.add(partOf.invoke(body, p));
    }

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("triage")) return false;
        try {
            String pkg = "com.claudemods.triage.body.";
            Class<?> bodyC = Class.forName(pkg + "Body");
            Class<?> healthC = Class.forName(pkg + "BodyHealth");
            Class<?> partC = Class.forName(pkg + "BodyPart");
            Class<?> stateC = Class.forName(pkg + "PartState");
            Class<?> diseaseC = Class.forName(pkg + "Disease");
            bodyOf = bodyC.getMethod("of", Player.class);
            tracks = bodyC.getMethod("tracks", Player.class);
            sync = bodyC.getMethod("sync", ServerPlayer.class);
            mirror = bodyC.getMethod("mirror", ServerPlayer.class);
            applyEffects = Class.forName(pkg + "PartEffects").getMethod("apply", ServerPlayer.class, healthC);
            partOf = healthC.getMethod("part", partC);
            setDirty = healthC.getMethod("setDirty", boolean.class);
            has = healthC.getMethod("has", diseaseC);
            cure = healthC.getMethod("cure", diseaseC);
            bloodLoss = healthC.getMethod("bloodLoss");
            addBloodLoss = healthC.getMethod("addBloodLoss", float.class);
            painTicks = healthC.getMethod("painkillerTicks");
            setPainTicks = healthC.getMethod("setPainkillerTicks", int.class);
            stopBleeding = stateC.getMethod("stopBleeding");
            heal = stateC.getMethod("heal", float.class);
            dress = stateC.getMethod("dress");
            mend = stateC.getMethod("mend");
            disinfect = stateC.getMethod("disinfect");
            health = stateC.getField("health");
            max = stateC.getField("max");
            bleed = stateC.getField("bleed");
            breaks = stateC.getField("breaks");
            cracked = stateC.getField("cracked");
            infection = stateC.getField("infection");
            tourniquet = stateC.getField("tourniquet");
            parts = (Object[]) partC.getField("VALUES").get(null);
            fever = diseaseC.getField("FEVER").get(null);
            sepsis = diseaseC.getField("SEPSIS").get(null);
            ok = true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.warn("[alekseyshordes] Triage API changed; the pack's own meds fall back to plain healing.", e);
        }
        return ok;
    }

    public static @Nullable TriageBody of(ServerPlayer player) {
        if (!init()) return null;
        try {
            if (!(Boolean) tracks.invoke(null, player)) return null;
            return new TriageBody(player, bodyOf.invoke(null, player));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    // ---- small typed wrappers: a reflective failure after a successful init is a bug, so it surfaces ----

    private static float f(Field field, Object s) {
        try { return field.getFloat(s); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    private static int i(Field field, Object s) {
        try { return field.getInt(s); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    private static boolean b(Field field, Object s) {
        try { return field.getBoolean(s); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    private static Object call(Method m, @Nullable Object target, Object... args) {
        try { return m.invoke(target, args); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static boolean blacked(Object s) { return f(health, s) <= 0f; }
    private static boolean broken(Object s) { return i(breaks, s) > 0 || b(cracked, s); }
    private static float missing(Object s) { return blacked(s) ? 0f : f(max, s) - f(health, s); }

    // ---- what is wrong ----

    /** Worst bleed anywhere: 0 none, {@link #LIGHT}, {@link #HEAVY} or worse. */
    public int worstBleed() { return states.stream().mapToInt(s -> i(bleed, s)).max().orElse(0); }
    public boolean hasBleed(int level) { return states.stream().anyMatch(s -> i(bleed, s) == level); }
    public boolean broken() { return states.stream().anyMatch(TriageBody::broken); }
    public boolean blacked() { return states.stream().anyMatch(TriageBody::blacked); }
    public boolean hurt() { return states.stream().anyMatch(s -> missing(s) > 0.5f); }
    /** An infected wound, or the fever or blood poisoning it turns into. */
    public boolean woundInfected() {
        return states.stream().anyMatch(s -> i(infection, s) > 0)
                || (Boolean) call(has, body, fever) || (Boolean) call(has, body, sepsis);
    }
    public float bloodLoss() { return (Float) call(bloodLoss, body); }
    public int painkillerTicks() { return (Integer) call(painTicks, body); }
    /** Health left across all seven parts, 0 to 1. */
    public float ratio() {
        double have = 0, full = 0;
        for (Object s : states) { have += f(health, s); full += f(max, s); }
        return full <= 0 ? 1f : (float) (have / full);
    }

    // ---- test areas (/hordetest) ----

    /** Gives one ailment so its cure can be tried: light_bleed, heavy_bleed, fracture, blacked, infected_wound,
     * blood_loss, pain or damage. Returns false for any other name. */
    public boolean wound(String kind) {
        Object limb = states.get(states.size() - 1);
        try {
            switch (kind) {
                case "light_bleed" -> bleed.setInt(limb, LIGHT);
                case "heavy_bleed" -> bleed.setInt(limb, HEAVY);
                case "fracture", "pain" -> breaks.setInt(limb, 1);
                case "blacked" -> health.setFloat(limb, 0f);
                case "infected_wound" -> { bleed.setInt(limb, LIGHT); infection.setInt(limb, 1); }
                case "blood_loss" -> call(addBloodLoss, body, 0.4f);
                case "damage" -> { for (Object s : states) health.setFloat(s, f(max, s) * 0.4f); }
                default -> { return false; }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        return true;
    }

    /** Puts every part back to full: no bleeds, breaks, infection, fever or blood loss. */
    public void restore() {
        try {
            for (Object s : states) {
                call(stopBleeding, s);
                call(mend, s);
                call(disinfect, s);
                tourniquet.setBoolean(s, false);
                health.setFloat(s, f(max, s));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        cureFever();
        call(addBloodLoss, body, -1f);
    }

    // ---- treatments ----

    /** Closes and dresses up to {@code count} bleeds, worst first, ignoring any above {@code maxLevel}. */
    public void stopBleeds(int maxLevel, int count) {
        states.stream().filter(s -> i(bleed, s) > 0 && i(bleed, s) <= maxLevel)
                .sorted(Comparator.comparingInt((Object s) -> i(bleed, s)).reversed()).limit(count).forEach(s -> {
                    call(stopBleeding, s);
                    call(dress, s);
                    try { tourniquet.setBoolean(s, false); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
                });
    }

    /** Spends {@code amount} health on the most damaged parts first. Blacked-out parts need surgery and are skipped. */
    public void healWorst(float amount) {
        List<Object> order = new ArrayList<>(states);
        order.sort(Comparator.comparingDouble((Object s) -> f(health, s) / Math.max(1f, f(max, s))));
        float left = amount;
        for (Object s : order) {
            if (left <= 0f) break;
            if (!blacked(s)) left = (Float) call(heal, s, left);
        }
    }

    /** Heals every part that isn't blacked out by a share of its own maximum. */
    public void healEach(float share) {
        for (Object s : states) if (!blacked(s)) call(heal, s, f(max, s) * share);
    }

    /** Mends up to {@code count} broken bones. */
    public void mendBones(int count) { states.stream().filter(TriageBody::broken).limit(count).forEach(s -> call(mend, s)); }

    /** Brings up to {@code count} blacked-out parts back at a share of their maximum. */
    public void restoreBlacked(int count, float share) {
        states.stream().filter(TriageBody::blacked).limit(count).forEach(s -> {
            try { health.setFloat(s, Math.max(1f, f(max, s) * share)); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
        });
    }

    public void cleanWounds() { states.forEach(s -> call(disinfect, s)); }

    public void cureFever() {
        call(cure, body, fever);
        call(cure, body, sepsis);
    }

    public void restoreBlood(float share) { call(addBloodLoss, body, -share); }

    /** Pain relief for at least this long (never shortens what is already running). */
    public void relievePain(int ticks) { if (painkillerTicks() < ticks) call(setPainTicks, body, ticks); }

    /** Recomputes Triage's debuffs, the health bar and the client's body screen. */
    public void commit() {
        call(setDirty, body, true);
        call(applyEffects, null, player, body);
        call(mirror, null, player);
        call(sync, null, player);
    }
}
