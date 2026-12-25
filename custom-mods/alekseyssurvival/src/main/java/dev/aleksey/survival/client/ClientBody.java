package dev.aleksey.survival.client;

import dev.aleksey.survival.body.BodyPart;
import net.minecraft.nbt.CompoundTag;

/** The client's copy of the player's own body, as Body.forClient wrote it. Plain data, safe to load on either side. */
public final class ClientBody {
    private static volatile CompoundTag body = new CompoundTag();

    private ClientBody() {}

    public static void update(CompoundTag now) { body = now; }
    static void clear() { body = new CompoundTag(); }

    static boolean on() { return body.getBoolean("on"); }
    static int get(String key) { return body.getInt(key); }
    static boolean is(String key) { return body.getBoolean(key); }

    /** {health in percent, bleed level, broken}; a healthy part before the first update. */
    static int[] part(BodyPart p) {
        int[] v = body.getIntArray(p.id);
        return v.length == 3 ? v : new int[] {100, 0, 0};
    }

    static boolean lost(BodyPart p) { return part(p)[0] == 0; }

    public static boolean sprintBlocked() { return is("noSprint"); }
}
