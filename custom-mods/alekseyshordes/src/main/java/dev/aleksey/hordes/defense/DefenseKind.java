package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The Home Block and the seven refractories. Each has its own health and its own repair tag
 * (data/alekseyshordes/tags/item/repair/&lt;id&gt;.json), which the pack overrides with tier materials.
 * Health numbers are a first draft for playtesting (x4 after the first playtest, 2026-12-15).
 */
public enum DefenseKind {
    HOME("home", 0, 2000),
    R1("r1", 1, 3200),
    R2("r2", 2, 4800),
    R3("r3", 3, 7200),
    R4("r4", 4, 10400),
    R5("r5", 5, 14400),
    R6("r6", 6, 20000),
    R7("r7", 7, 28000);

    private final String id;
    private final int tier;
    private final int maxHealth;
    private final TagKey<Item> repairTag;

    DefenseKind(String id, int tier, int maxHealth) {
        this.id = id;
        this.tier = tier;
        this.maxHealth = maxHealth;
        this.repairTag = ItemTags.create(AlekseysHordes.id("repair/" + id));
    }

    public String id() { return id; }
    public int tier() { return tier; }
    public int maxHealth() { return maxHealth; }
    public TagKey<Item> repairTag() { return repairTag; }
    public boolean isHome() { return this == HOME; }

    /** Health restored by one repair item: 5% of max, at least 1. */
    public int repairPerItem() { return Math.max(1, maxHealth / 20); }

    public String blockId() { return isHome() ? "home_block" : "refractory_" + id; }

    public static DefenseKind byId(String id) {
        for (DefenseKind k : values()) if (k.id.equals(id)) return k;
        return null;
    }
}
