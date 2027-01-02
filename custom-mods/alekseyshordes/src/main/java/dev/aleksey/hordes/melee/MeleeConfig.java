package dev.aleksey.hordes.melee;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Every melee number (config/alekseyshordes-melee.toml). Defaults of the lists: {@link Family} and {@link Weapon}. */
public final class MeleeConfig {
    public static final ModConfigSpec SPEC;
    public static final DoubleValue TORSO, ARM, LEG, HELD_DAMAGE, HELD_PUSH, TOUGH_STUN, HUNGER;
    public static final IntValue STUN_BREAK;
    public static final ModConfigSpec.BooleanValue SHOW_HIT;
    public static final Map<Family, FamilyNumbers> FAMILIES = new EnumMap<>(Family.class);
    public static final Map<Weapon, WeaponNumbers> WEAPONS = new EnumMap<>(Weapon.class);

    public record FamilyNumbers(ModConfigSpec.ConfigValue<List<? extends Integer>> damage, IntValue noise, DoubleValue reach, IntValue arc, IntValue targets,
                                IntValue hold, IntValue windup, DoubleValue push, IntValue stun, IntValue heldStun) {}

    public record WeaponNumbers(DoubleValue speed, DoubleValue reach, DoubleValue stun) {}

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("aim");
        TORSO = b.comment("Share of head damage for a hit on the torso").defineInRange("torso", 0.7, 0.0, 1.0);
        ARM = b.comment("Share of head damage for a hit on an arm").defineInRange("arm", 0.5, 0.0, 1.0);
        LEG = b.comment("Share of head damage for a hit on the legs").defineInRange("leg", 0.5, 0.0, 1.0);
        SHOW_HIT = b.comment("Show above the hotbar which part each melee swing hit").define("showHit", true);
        b.pop();
        b.push("held");
        HELD_DAMAGE = b.comment("A fully held swing does this many times the damage of a quick one").defineInRange("damage", 1.5, 1.0, 10.0);
        HELD_PUSH = b.comment("Extra push of a fully held swing").defineInRange("push", 0.3, 0.0, 3.0);
        HUNGER = b.comment("Food exhaustion of a swing that hits; a held one costs twice that (vanilla: 0.1)").defineInRange("hunger", 0.1, 0.0, 4.0);
        b.pop();
        b.push("stun");
        STUN_BREAK = b.comment("Ticks after a stun before the same zombie can be stunned again").defineInRange("pause", 30, 0, 1200);
        TOUGH_STUN = b.comment("Brutes are only stunned by held swings, for this share of the time. Juggernauts and bosses never are").defineInRange("brutes", 0.5, 0.0, 1.0);
        b.pop();
        b.comment("damage: to a zombie's head, for weapons of H0 to H5. noise: blocks a hit is heard. reach: blocks. arc: degrees from side to side.",
                "targets: most zombies one swing hits. hold: ticks to hold the button for a held swing. windup: ticks before the blow lands.",
                "push: extra knockback. stun, heldStun: ticks (20 = 1 second).").push("families");
        for (Family f : Family.values()) {
            b.push(f.id());
            FAMILIES.put(f, new FamilyNumbers(
                    b.defineList("damage", f.damage, () -> 1, o -> o instanceof Integer i && i >= 0),
                    b.defineInRange("noise", f.noise, 0, 128), b.defineInRange("reach", f.reach, 1.0, 8.0), b.defineInRange("arc", f.arc, 5, 360),
                    b.defineInRange("targets", f.targets, 1, 20), b.defineInRange("hold", f.hold, 2, 100), b.defineInRange("windup", f.windup, 0, 20),
                    b.defineInRange("push", f.push, 0.0, 3.0), b.defineInRange("stun", f.stun, 0, 200), b.defineInRange("heldStun", f.heldStun, 0, 200)));
            b.pop();
        }
        b.pop();
        b.comment("speed: swings per second. reach: blocks on top of the family's. stun: times the family's.").push("weapons");
        for (Weapon w : Weapon.values()) {
            b.push(w.id());
            WEAPONS.put(w, new WeaponNumbers(b.defineInRange("speed", w.speed, 0.2, 4.0), b.defineInRange("reach", w.reach, -2.0, 4.0), b.defineInRange("stun", w.stun, 0.0, 5.0)));
            b.pop();
        }
        b.pop();
        SPEC = b.build();
    }

    private MeleeConfig() {}
}
