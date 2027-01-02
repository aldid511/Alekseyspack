package dev.aleksey.hordes.loot;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.gun.GunDurability;
import dev.aleksey.hordes.kit.Kits;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Loads the loot pools (data/alekseyshordes/scavenge/*.json) and turns what {@link LootRoller} rolls into items. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Scavenge {
    private static final double GROUP_RANGE = 64, GROUP_MAX = 2.5;
    /** Saved on the player: containers searched since the last gun. */
    private static final String DRY = "ah_loot_dry";
    private static volatile LootRoller roller = new LootRoller(Map.of());

    /** One stack and how rare it is (0 to 3). */
    public record Found(ItemStack stack, int rarity) {}

    private Scavenge() {}

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(new Gson(), "scavenge") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                Map<String, JsonElement> ours = new HashMap<>();
                files.forEach((id, json) -> { if (id.getNamespace().equals(AlekseysHordes.MODID)) ours.put(id.getPath(), json); });
                roller = new LootRoller(ours);
            }
        });
    }

    public static LootRoller roller() { return roller; }

    /** H0 to H5 by week, or endless. */
    public static int tier(ServerLevel level) {
        int week = HordeState.get(level.getServer()).week;
        return NightPlan.isEndless(week) ? LootRoller.ENDLESS : NightPlan.tier(week);
    }

    static List<Found> roll(ServerLevel level, BlockPos pos, String table, int danger, @Nullable Player who, boolean restocked, double bonus) {
        double group = 1;
        if (who != null) {
            long near = level.players().stream().filter(p -> !p.isSpectator() && p.blockPosition().closerThan(pos, GROUP_RANGE)).count();
            group = Math.min(GROUP_MAX, 1 + LootConfig.GROUP_BONUS.get() * Math.max(0, near - 1));
        }
        double amount = LootConfig.AMOUNT.get() * group * (restocked ? LootConfig.RESTOCK.get() : 1) * bonus;
        int dry = who == null ? 0 : saved(who).getInt(DRY);
        table = pool(level, pos, table);
        List<LootRoller.Drop> drops = roller.roll(table, new LootRoller.Context(tier(level), danger, amount, ammoOf(who), dry, HordeState.get(level.getServer()).week, LootPlace.at(level, pos)), new SplittableRandom(level.getRandom().nextLong()));
        // scraps never hold a gun, and a blocked room's extra pool comes with a box that counts already
        if (who != null && !table.startsWith("scraps") && !table.startsWith("behind_")) saved(who).putInt(DRY, drops.stream().anyMatch(d -> d.isGun() && d.rarity() > 0) ? 0 : dry + 1);
        List<Found> out = new ArrayList<>();
        for (LootRoller.Drop d : drops) items(level, d, out);
        return out;
    }

    /** The pool a container rolls there: the military place's own, or the one for this kind of place, or the usual one. */
    static String pool(ServerLevel level, BlockPos pos, String table) {
        String site = LootDanger.site(level, pos);
        if (site != null && roller.tableNames().contains(site + "-" + table)) return site + "-" + table;
        return roller.pool(table, LootPlace.at(level, pos));
    }

    /** What a dead zombie of this tier and place has on it. Nothing here counts for the pity of the containers. */
    public static List<ItemStack> body(ServerLevel level, String table, int tier, String place, @Nullable Player who) {
        List<Found> out = new ArrayList<>();
        var context = new LootRoller.Context(Math.min(tier, LootRoller.ENDLESS), 0, 1, ammoOf(who), 0, HordeState.get(level.getServer()).week, place);
        for (LootRoller.Drop d : roller.roll(table, context, new SplittableRandom(level.getRandom().nextLong()))) items(level, d, out);
        return out.stream().map(Found::stack).toList();
    }

    private static CompoundTag saved(Player p) {
        CompoundTag data = p.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Ammo for the guns this player carries. */
    private static Set<String> ammoOf(@Nullable Player p) {
        Set<String> out = new HashSet<>();
        if (p != null) for (ItemStack s : p.getInventory().items) {
            String gun = s.isEmpty() ? "" : s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("GunId");
            String ammo = gun.isEmpty() ? null : roller.ammoOf(gun);
            if (ammo != null) out.add(ammo);
        }
        return out;
    }

    private static void items(ServerLevel level, LootRoller.Drop d, List<Found> out) {
        ItemStack one = Kits.parse(level.registryAccess(), d.spec(), 1);
        if (one.isEmpty()) return; // that mod is missing
        if (d.isGun()) GunDurability.wear(one, level.getRandom(), d.wearMin(), d.wearMax());
        else if (d.wearMax() > 0 && one.isDamageableItem())
            one.setDamageValue(one.getMaxDamage() * (d.wearMin() + level.getRandom().nextInt(d.wearMax() - d.wearMin() + 1)) / 100);
        for (int left = d.count(); left > 0; left -= one.getMaxStackSize()) {
            out.add(new Found(one.copyWithCount(Math.min(left, one.getMaxStackSize())), d.rarity()));
        }
    }

    /** Plain items of the pools that don't exist, and pools that point nowhere. */
    static List<String> problems(ServerLevel level) {
        List<String> out = new ArrayList<>(roller.brokenReferences());
        for (String id : roller.itemIds()) if (Kits.parse(level.registryAccess(), id, 1).isEmpty()) out.add(id);
        return out;
    }
}
