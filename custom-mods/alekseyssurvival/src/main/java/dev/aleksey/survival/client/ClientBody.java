package dev.aleksey.survival.client;

import dev.aleksey.survival.body.Body;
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
    static String text(String key) { return body.getString(key); }
    static boolean is(String key) { return body.getBoolean(key); }

    /** {health in percent, bleed level, broken, burn: 1 = burned, 2 = acid still eats it}; a healthy part before the first update. */
    static int[] part(BodyPart p) {
        int[] v = body.getIntArray(p.id);
        return v.length == 4 ? v : new int[] {100, 0, 0, 0};
    }

    static boolean lost(BodyPart p) { return part(p)[0] == 0; }

    /** As Body.trouble on the server. */
    static float trouble(BodyPart p) { return Body.trouble(part(p)[0], part(p)[2] == 1); }
    static float legs() { return Body.both(trouble(BodyPart.LEFT_LEG), trouble(BodyPart.RIGHT_LEG)); }
    static float arms() { return Body.both(trouble(BodyPart.LEFT_ARM), trouble(BodyPart.RIGHT_ARM)); }

    /** 0 to 1: how dazed you are. Fades out over a concussion's last seconds; a lost head stays a little dazed until surgery. */
    static float daze() {
        if (!on() || get("passOut") > 0) return 0f;
        float lost = lost(BodyPart.HEAD) && !is("painkiller") ? 0.35f : 0f;
        return Math.max(lost, Math.min(1f, get("concussion") / 8f));
    }

    public static boolean sprintBlocked() { return is("noSprint"); }
}
