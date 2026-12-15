package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The Home Block and the seven refractories. Each has its own health and its own repair tag
 * (data/alekseyshordes/tags/item/repair/&lt;id&gt;.json), which the pack overrides with tier materials.
 * Health numbers are a first draft for playtesting.
 */
public enum DefenseKind {
    HOME("home", 0, 500),
    R1("r1", 1, 800),
    R2("r2", 2, 1200),
    R3("r3", 3, 1800),
    R4("r4", 4, 2600),
    R5("r5", 5, 3600),
    R6("r6", 6, 5000),
    R7("r7", 7, 7000);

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
