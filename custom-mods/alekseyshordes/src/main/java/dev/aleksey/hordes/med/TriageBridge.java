package dev.aleksey.hordes.med;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Talks to Triage (com.claudemods.triage) by reflection, so this mod builds and runs without it
 * and never ships or patches its jar. If Triage moved something, timed medicine switches itself off.
 */
public final class TriageBridge {
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean tried;
    private static boolean ok;
    private static Method kindOf;      // Medicine.kindOf(ItemStack) -> MedicineKind

    private TriageBridge() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("triage")) return false;
        try {
            Class<?> medicine = Class.forName("com.claudemods.triage.med.Medicine");
            kindOf = medicine.getMethod("kindOf", ItemStack.class);
            ok = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            ok = false;
        }
        if (!ok) LOG.warn("[alekseyshordes] Triage found but its API changed; timed medicine is off.");
        return ok;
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
}
