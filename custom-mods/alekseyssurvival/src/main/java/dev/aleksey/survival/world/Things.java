package dev.aleksey.survival.world;

import dev.aleksey.survival.AlekseysSurvival;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers what lies around in the world: bodies, dropped clothes, piles. */
public final class Things {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, AlekseysSurvival.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Corpse>> CORPSE = ENTITIES.register("body",
            () -> EntityType.Builder.<Corpse>of(Corpse::new, MobCategory.MISC).sized(1.2f, 0.4f).noSummon().fireImmune().clientTrackingRange(4).updateInterval(20).build("body"));

    private Things() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        SearchMenu.MENUS.register(modBus);
    }

    /** Puts it in, in stacks no larger than they may be, and returns what finds no room. */
    static ItemStack put(net.minecraft.world.SimpleContainer box, ItemStack stack) {
        ItemStack left = stack.copy();
        while (!left.isEmpty()) {
            int n = Math.min(left.getCount(), left.getMaxStackSize());
            ItemStack over = box.addItem(left.copyWithCount(n));
            left.shrink(n - over.getCount());
            if (!over.isEmpty()) break;
        }
        return left;
    }

    /** Slot by slot, also what an item in it holds. */
    static ListTag save(Container box, HolderLookup.Provider reg) {
        ListTag list = new ListTag();
        for (int i = 0; i < box.getContainerSize(); i++) {
            if (box.getItem(i).isEmpty()) continue;
            CompoundTag t = new CompoundTag();
            t.putInt("At", i);
            t.put("Item", box.getItem(i).save(reg));
            list.add(t);
        }
        return list;
    }

    static void load(Container box, ListTag list, HolderLookup.Provider reg) {
        for (Tag t : list) {
            CompoundTag c = (CompoundTag) t;
            int at = c.getInt("At");
            if (at >= 0 && at < box.getContainerSize()) ItemStack.parse(reg, c.getCompound("Item")).ifPresent(s -> box.setItem(at, s));
        }
    }
}
