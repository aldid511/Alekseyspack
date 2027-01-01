package dev.aleksey.survival.body;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.bars.Stress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * One player's body and bars: a data attachment, saved with the player, new after a death. Lives on the server; the
 * client gets {@link #forClient()} (client.ClientBody). Plain state and treatments only: what happens over time is in
 * Hearts, Down, bars.Stress and bars.Infection.
 */
public final class Body implements INBTSerializable<CompoundTag> {
    public static final int NONE = 0, LIGHT = 1, HEAVY = 2;
    /** Below this percent of its health a part is badly hurt, and you feel it. */
    public static final int BAD = 50;

    /** One of the seven parts. */
    public static final class State {
        float health;
        int bleed, bleedTicks;
        boolean broken;

        public float health() { return health; }
        public int bleed() { return bleed; }
        public boolean broken() { return broken; }
        public boolean lost() { return health <= 0f; }
    }

    private final State[] parts = new State[BodyPart.values().length];

    // Ticks unless they say otherwise. Not grouped into objects: they are all just counters in one save.
    /** Since the last hit taken, and since the last hit taken or given. */
    public int sinceHit = 100000, sinceFight = 100000;
    /** Left on the ground, 0 = not knocked down; how far a friend is with pulling you up; until you can get up alone again. */
    public int down, revive, soloWait;
    /** Pain relief left. */
    public int painkiller;
    public float stress, infection;
    /** Left before you turn, while the infection bar is full. */
    public int turning;
    /** Left of passing out: black screen first, then getting up. */
    public int passingOut;
    /** Sprinting so far, or negative while you catch your breath. */
    public int sprinted;
    /** Until each medicine can be taken again, by its id. */
    public final Map<String, Integer> waits = new HashMap<>();
    /** How much of each habit is still in the body, by its id (bars.Habit). Addiction would build on this. */
    public final Map<String, Float> doses = new HashMap<>();

    public Body() {
        for (BodyPart p : BodyPart.values()) {
            State s = new State();
            s.health = SurvivalConfig.SPEC.isLoaded() ? p.max() : 1000; // clamped when first used
            parts[p.ordinal()] = s;
        }
    }

    public static Body of(Player p) { return p.getData(AlekseysSurvival.BODY); }

    /** Creative players and spectators keep vanilla hearts, and nothing happens to their body. */
    public static boolean tracks(Player p) { return !p.isCreative() && !p.isSpectator(); }

    public State part(BodyPart p) {
        State s = parts[p.ordinal()];
        if (s.health > p.max()) s.health = p.max();
        return s;
    }

    // ---- what is wrong ----

    private static List<BodyPart> all(Predicate<BodyPart> test) { return Arrays.stream(BodyPart.values()).filter(test).toList(); }
    private boolean any(Predicate<BodyPart> test) { return Arrays.stream(BodyPart.values()).anyMatch(test); }

    public boolean lost(BodyPart p) { return part(p).lost(); }
    public boolean lost() { return any(this::lost); }
    public boolean broken() { return any(p -> part(p).broken); }
    public boolean hurt() { return any(p -> !lost(p) && part(p).health < p.max() - 0.5f); }
    public boolean bleeding() { return worstBleed() > NONE; }
    public boolean bleeds(int level) { return any(p -> part(p).bleed == level); }
    public int worstBleed() { return Arrays.stream(parts).mapToInt(s -> s.bleed).max().orElse(NONE); }
    public boolean down() { return down > 0; }
    /** A broken or lost leg. */
    public boolean limping() { return any(p -> p.leg() && (lost(p) || part(p).broken)); }
    /** How much an injury of this part takes from you: 0 = nothing, 1 = the part is lost. */
    public static float trouble(int percent, boolean broken) { return percent == 0 ? 1f : broken ? 0.75f : percent < BAD ? 0.4f : 0f; }
    public static float both(float a, float b) { return Math.max(a, b) + 0.35f * Math.min(a, b); }
    /** Health in percent, 0 only when lost. */
    public int percent(BodyPart p) {
        State s = part(p);
        return s.lost() ? 0 : Math.max(1, Math.round(100 * s.health / p.max()));
    }
    public float trouble(BodyPart p) { return trouble(percent(p), part(p).broken); }
    public boolean trouble() { return any(p -> trouble(p) > 0); }
    public float legs() { return both(trouble(BodyPart.LEFT_LEG), trouble(BodyPart.RIGHT_LEG)); }
    public float arms() { return both(trouble(BodyPart.LEFT_ARM), trouble(BodyPart.RIGHT_ARM)); }
    /** Health left across all parts, 0 to 1. */
    public float ratio() {
        float have = 0, full = 0;
        for (BodyPart p : BodyPart.values()) { have += part(p).health; full += p.max(); }
        return have / full;
    }

    // ---- getting hurt ----

    /** Returns true if this took the part's last health. */
    public boolean damage(BodyPart p, float amount) {
        State s = part(p);
        if (s.lost()) return false;
        s.health = Math.max(0f, s.health - amount);
        return s.lost();
    }

    public void bleed(BodyPart p, int level) {
        State s = part(p);
        if (level < s.bleed) return;
        s.bleed = level;
        s.bleedTicks = 0;
    }

    public void breakBone(BodyPart p) { part(p).broken = true; }

    // ---- treatments ----

    /** The part a treatment starts with, if somebody chose one. Only set while a medicine is applied. */
    public @javax.annotation.Nullable BodyPart first;

    private int turn(State s) { return first != null && part(first) == s ? 0 : 1; }

    /** Closes up to count bleeds, worst first, ignoring any above maxLevel. */
    public void stopBleeds(int maxLevel, int count) {
        Arrays.stream(parts).filter(s -> s.bleed > NONE && s.bleed <= maxLevel)
                .sorted(Comparator.comparingInt((State s) -> turn(s)).thenComparingInt(s -> -s.bleed)).limit(count).forEach(s -> s.bleed = NONE);
    }

    /** A tourniquet: up to count heavy bleeds become light ones. */
    public void tieOff(int count) {
        Arrays.stream(parts).filter(s -> s.bleed == HEAVY).sorted(Comparator.comparingInt(this::turn)).limit(count).forEach(s -> { s.bleed = LIGHT; s.bleedTicks = 0; });
    }

    /** Spends HP on the most damaged parts first. Lost parts need surgery and are skipped. */
    public void healWorst(float amount) {
        List<BodyPart> order = new ArrayList<>(all(p -> !lost(p)));
        order.sort(Comparator.comparingDouble(p -> turn(part(p)) + part(p).health / p.max()));
        for (BodyPart p : order) {
            float used = Math.min(amount, p.max() - part(p).health);
            part(p).health += used;
            amount -= used;
        }
    }

    /** Heals every part that isn't lost by a share of its own HP. */
    public void healEach(float share) {
        for (BodyPart p : BodyPart.values()) if (!lost(p)) part(p).health = Math.min(p.max(), part(p).health + p.max() * share);
    }

    /** A heavy bleed wears its part down, but never takes the last of it. */
    void drain(BodyPart p, float amount) {
        State s = part(p);
        s.health = Math.max(Math.min(s.health, 1f), s.health - amount);
    }

    /** The slow healing of every tick's worth: parts that are not lost, broken or bleeding. */
    void mendSlowly(float amount) {
        for (BodyPart p : BodyPart.values()) {
            State s = part(p);
            if (!s.lost() && !s.broken && s.bleed == NONE) s.health = Math.min(p.max(), s.health + amount);
        }
    }

    /** Mends up to count broken bones. */
    public void mendBones(int count) { Arrays.stream(parts).filter(s -> s.broken).sorted(Comparator.comparingInt(this::turn)).limit(count).forEach(s -> s.broken = false); }

    /** Brings up to count lost parts back at a share of their HP. */
    public void restore(int count, float share) {
        all(this::lost).stream().sorted(Comparator.comparingInt(p -> turn(part(p)))).limit(count).forEach(p -> part(p).health = Math.max(1f, p.max() * share));
    }

    /** Good as new: every part, both bars, every wait. */
    public void reset() {
        for (BodyPart p : BodyPart.values()) {
            State s = parts[p.ordinal()];
            s.health = p.max();
            s.bleed = NONE;
            s.broken = false;
        }
        down = revive = soloWait = painkiller = turning = passingOut = sprinted = 0;
        stress = infection = 0f;
        waits.clear();
        doses.clear();
    }

    // ---- saving and sending ----

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        for (BodyPart p : BodyPart.values()) {
            State s = part(p);
            CompoundTag c = new CompoundTag();
            c.putFloat("health", s.health);
            c.putInt("bleed", s.bleed);
            c.putInt("bleedTicks", s.bleedTicks);
            c.putBoolean("broken", s.broken);
            t.put(p.id, c);
        }
        t.putInt("down", down);
        t.putInt("soloWait", soloWait);
        t.putInt("painkiller", painkiller);
        t.putFloat("stress", stress);
        t.putFloat("infection", infection);
        t.putInt("turning", turning);
        t.putInt("passingOut", passingOut);
        CompoundTag w = new CompoundTag();
        waits.forEach(w::putInt);
        t.put("waits", w);
        CompoundTag d = new CompoundTag();
        doses.forEach(d::putFloat);
        t.put("doses", d);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag t) {
        for (BodyPart p : BodyPart.values()) {
            if (!t.contains(p.id)) continue; // a part added later
            CompoundTag c = t.getCompound(p.id);
            State s = parts[p.ordinal()];
            s.health = c.getFloat("health");
            s.bleed = c.getInt("bleed");
            s.bleedTicks = c.getInt("bleedTicks");
            s.broken = c.getBoolean("broken");
        }
        down = t.getInt("down");
        soloWait = t.getInt("soloWait");
        painkiller = t.getInt("painkiller");
        stress = t.getFloat("stress");
        infection = t.getFloat("infection");
        turning = t.getInt("turning");
        passingOut = t.getInt("passingOut");
        waits.clear();
        CompoundTag w = t.getCompound("waits");
        for (String k : w.getAllKeys()) waits.put(k, w.getInt(k));
        doses.clear();
        CompoundTag d = t.getCompound("doses");
        for (String k : d.getAllKeys()) doses.put(k, d.getFloat(k));
    }

    /** What the player's own screen needs. Rounded, so an unchanged body gives an equal tag and is not sent again. */
    CompoundTag forClient(Player player) {
        CompoundTag t = new CompoundTag();
        for (BodyPart p : BodyPart.values()) {
            State s = part(p);
            // health in percent (0 only when lost), bleed level, broken
            t.putIntArray(p.id, new int[] {percent(p), s.bleed, s.broken ? 1 : 0});
        }
        t.putBoolean("on", tracks(player));
        t.putInt("down", Mth.positiveCeilDiv(down, 20));
        t.putInt("revive", Math.round(100f * revive / (20f * SurvivalConfig.REVIVE_SECONDS.get())));
        t.putBoolean("painkiller", painkiller > 0);
        t.putInt("stress", (int) stress);
        Stress.Calm calm = Stress.calming(player, this);
        t.putString("calm", calm == null ? "" : calm.id);
        t.putInt("immune", Math.round(100 * Infection.immuneShare(player, this)));
        t.putInt("infection", (int) infection);
        t.putInt("turning", Mth.positiveCeilDiv(turning, 20));
        t.putInt("passOut", passingOut == 0 ? 0 : passingOut > PassOutTimes.UP ? 2 : 1);
        t.putInt("greenHearts", Infection.heartsLost(this));
        t.putInt("darkHearts", Stress.heartsLost(this));
        t.putBoolean("breathless", sprinted < 0);
        t.putBoolean("noSprint", down() || passingOut > 0 || !Stress.maySprint(this));
        return t;
    }

    /** Ticks of passing out: the black screen, then getting up. */
    public static final class PassOutTimes {
        public static final int BLACK = 60, UP = 40;
        private PassOutTimes() {}
    }
}
