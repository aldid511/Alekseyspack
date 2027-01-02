package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * How a kind of weapon fights. The numbers here are the defaults of config/alekseyshordes-melee.toml ({@link MeleeConfig});
 * read them from there with {@link #get()}. Angles in degrees, times in ticks (20 = 1 second).
 */
public enum Family {
    //    noise, reach, arc, targets, hold, windup, push, stun, heldStun, damage H0 to H5
    KNIFE(8, 2.7, 50, 1, 8, 1, 0.0, 0, 6, 5, 6, 7, 8, 9, 10),
    BLADE(8, 3.2, 120, 3, 12, 2, 0.0, 0, 10, 9, 11, 12, 14, 15, 17),
    CLUB(12, 3.0, 90, 2, 14, 3, 0.35, 10, 30, 7, 8, 9, 11, 12, 13),
    HEAVY(20, 3.3, 80, 3, 20, 5, 0.5, 12, 34, 14, 16, 18, 21, 23, 25),
    SPEAR(8, 4.3, 30, 2, 12, 2, 0.2, 0, 10, 7, 8, 9, 11, 12, 13);

    final int noise, arc, targets, hold, windup, stun, heldStun;
    final double reach, push;
    final List<Integer> damage;
    /** Items put in a family by hand: data/alekseyshordes/tags/item/melee/. */
    final TagKey<Item> tag = TagKey.create(Registries.ITEM, AlekseysHordes.id("melee/" + id()));

    Family(int noise, double reach, int arc, int targets, int hold, int windup, double push, int stun, int heldStun, Integer... damage) {
        this.noise = noise;
        this.reach = reach;
        this.arc = arc;
        this.targets = targets;
        this.hold = hold;
        this.windup = windup;
        this.push = push;
        this.stun = stun;
        this.heldStun = heldStun;
        this.damage = List.of(damage);
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public MeleeConfig.FamilyNumbers get() { return MeleeConfig.FAMILIES.get(this); }

    /** Full-swing damage to the head of a zombie, for a weapon of H tier 0-5. */
    public int damage(int tier) {
        List<? extends Integer> now = get().damage().get();
        return now.isEmpty() ? damage.get(tier) : now.get(Math.min(tier, now.size() - 1));
    }
}
