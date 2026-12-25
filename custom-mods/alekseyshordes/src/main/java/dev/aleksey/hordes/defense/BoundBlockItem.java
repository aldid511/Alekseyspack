package dev.aleksey.hordes.defense;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** The Home Block and Spawn Bed items: never inside a bundle or shulker box. The rest is in {@link HomeRules}. */
public class BoundBlockItem extends BlockItem {
    public BoundBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean canFitInsideContainerItems() { return false; }
}
