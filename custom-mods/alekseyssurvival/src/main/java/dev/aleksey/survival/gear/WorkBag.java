package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** The five work bags. What each takes is the item tag alekseyssurvival:bag/&lt;id&gt; (data/alekseyssurvival/tags/item/bag). */
public enum WorkBag {
    /** Two high, because a tool is: nine of them stand side by side. */
    TOOL("tool_bag", 0, 9, 2, false),
    ORE("ore_bag", 0, 9, 1, false),
    BLOCK("block_bag", 0, 9, 1, true),
    BUILDERS("builders_bag", 1, 9, 2, true),
    ELECTRONICS("electronics_bag", 2, 9, 2, false);

    public final String id;
    public final int tier, width, height;
    /** You can place blocks straight out of it. */
    public final boolean builds;
    public final TagKey<Item> takes;

    WorkBag(String id, int tier, int width, int height, boolean builds) {
        this.id = id;
        this.tier = tier;
        this.width = width;
        this.height = height;
        this.builds = builds;
        takes = TagKey.create(Registries.ITEM, AlekseysSurvival.id("bag/" + id));
    }
}
