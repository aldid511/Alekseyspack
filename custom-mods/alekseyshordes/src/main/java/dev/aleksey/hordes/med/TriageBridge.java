package dev.aleksey.hordes.med;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Talks to Triage (com.claudemods.triage) by reflection, so this mod builds and runs without it
 * and never ships or patches its jar. Every call fails soft: if Triage moved something, timed
 * medicine switches itself off and Triage behaves exactly as stock.
 */
public final class TriageBridge {
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean tried;
    private static boolean ok;
    private static Method kindOf;      // Medicine.kindOf(ItemStack) -> MedicineKind
    private static Method hasWork;     // Medicine.hasWork(BodyHealth, MedicineKind)
    private static Method bodyOf;      // Body.of(Player) -> BodyHealth
    private static Method tracks;      // Body.tracks(Player)
    private static Method autoTarget;  // Medicine.autoTarget(BodyHealth, MedicineKind) -> BodyPart
    private static Method applyTo;     // Medicine.applyTo(healer, patient, kind, part, stack, quality)
    private static Method begin;       // Treatments.begin(ServerPlayer, ServerPlayer, MedicineKind, InteractionHand)

    private TriageBridge() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("triage")) return false;
        try {
            Class<?> medicine = Class.forName("com.claudemods.triage.med.Medicine");
            Class<?> body = Class.forName("com.claudemods.triage.body.Body");
            Class<?> treatments = Class.forName("com.claudemods.triage.med.Treatments");
            kindOf = medicine.getMethod("kindOf", ItemStack.class);
            bodyOf = body.getMethod("of", Player.class);
            tracks = body.getMethod("tracks", Player.class);
            hasWork = find(medicine, "hasWork", 2);
            begin = find(treatments, "begin", 4);
            autoTarget = find(medicine, "autoTarget", 2);
            applyTo = find(medicine, "applyTo", 6);
            ok = hasWork != null && begin != null;
        } catch (ReflectiveOperationException | LinkageError e) {
            ok = false;
        }
        if (!ok) LOG.warn("[alekseyshordes] Triage found but its API changed; timed medicine is off.");
        return ok;
    }

    private static @Nullable Method find(Class<?> owner, String name, int params) {
        for (Method m : owner.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == params) return m;
        }
        return null;
    }

    /** Triage's medicine kind for this stack (an enum constant), or null if it isn't medicine. */
    public static @Nullable Enum<?> kind(ItemStack stack) {
        if (stack.isEmpty() || !init()) return null;
        try {
            Object k = kindOf.invoke(null, stack);
            return k instanceof Enum<?> e ? e : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** True when Triage would actually do something with this kind on this player right now. */
    public static boolean hasWork(Player player, Enum<?> kind) {
        if (!init()) return false;
        try {
            if (!(Boolean) tracks.invoke(null, player)) return false;
            return (Boolean) hasWork.invoke(null, bodyOf.invoke(null, player), kind);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Treats the player themself on the part that needs the medicine most, WITHOUT Triage's
     * "Pick a part" screen, whatever the world's Triage config says (existing worlds keep their
     * own copy of it, with the minigame on). Falls back to Triage's own flow if its API moved.
     */
    public static void treat(ServerPlayer player, Enum<?> kind, InteractionHand hand) {
        if (!init()) return;
        try {
            ItemStack stack = player.getItemInHand(hand);
            if (autoTarget != null && applyTo != null && kind(stack) == kind) {
                Object body = bodyOf.invoke(null, player);
                Object part = autoTarget.invoke(null, body, kind);
                applyTo.invoke(null, player, player, kind, part, stack, 1.0F);
                return;
            }
            begin.invoke(null, player, player, kind, hand);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.warn("[alekseyshordes] Triage treatment failed", e);
        }
    }

    /** Triage's own right-click path: with nothing to treat it just explains why (message, no screen). */
    public static void refuse(ServerPlayer player, Enum<?> kind, InteractionHand hand) {
        if (!init()) return;
        try {
            begin.invoke(null, player, player, kind, hand);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.warn("[alekseyshordes] Triage refusal failed", e);
        }
    }
}
