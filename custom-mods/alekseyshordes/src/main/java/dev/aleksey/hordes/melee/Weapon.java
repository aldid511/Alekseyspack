package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Our own melee weapons. New one: a row here, its recipe in scripts/gen-melee.py, then run that script.
 * Speed (swings per second), reach (blocks on top of the family's) and stun (times the family's) are the defaults of
 * config/alekseyshordes-melee.toml. Damage comes from the family and the tier.
 */
public enum Weapon {
    SHIV(Family.KNIFE, 0, 2.0, -0.2, 1, 90),
    KITCHEN_KNIFE(Family.KNIFE, 0, 1.9, 0, 1, 130),
    COMBAT_KNIFE(Family.KNIFE, 3, 2.0, 0, 1, 700),
    MACHETE(Family.BLADE, 1, 1.6, 0, 1, 300),
    SWORD(Family.BLADE, 3, 1.5, 0.1, 1, 900),
    KATANA(Family.BLADE, 4, 1.7, 0.3, 1, 1000),
    BASEBALL_BAT(Family.CLUB, 0, 1.3, 0.1, 1, 120),
    LEAD_PIPE(Family.CLUB, 0, 1.1, 0, 1.25, 220),
    NAIL_BAT(Family.CLUB, 1, 1.2, 0.1, 1, 200),
    PIPE_WRENCH(Family.CLUB, 1, 1.1, 0, 1.25, 400),
    CROWBAR(Family.CLUB, 1, 1.2, 0, 1.25, 500),
    POLICE_BATON(Family.CLUB, 2, 1.5, 0, 1, 600),
    FIRE_AXE(Family.HEAVY, 2, 0.9, 0, 1, 600),
    SLEDGEHAMMER(Family.HEAVY, 3, 0.75, 0, 1.3, 900),
    SHARPENED_POLE(Family.SPEAR, 0, 1.2, 0.2, 1, 90),
    PITCHFORK(Family.SPEAR, 1, 1.1, 0, 1, 300);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlekseysHordes.MODID);
    public static final Map<Weapon, DeferredItem<WeaponItem>> ALL = new EnumMap<>(Weapon.class);

    static {
        for (Weapon w : values()) ALL.put(w, ITEMS.register(w.id(), () -> new WeaponItem(w)));
    }

    public final Family family;
    public final int tier;
    final double speed, reach, stun;
    final int durability;

    Weapon(Family family, int tier, double speed, double reach, double stun, int durability) {
        this.family = family;
        this.tier = tier;
        this.speed = speed;
        this.reach = reach;
        this.stun = stun;
        this.durability = durability;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public Item item() { return ALL.get(this).get(); }

    public MeleeConfig.WeaponNumbers get() { return MeleeConfig.WEAPONS.get(this); }

    /** Heavy weapons need both arms. */
    public boolean twoHanded() { return family == Family.HEAVY; }

    /** What it hits for against anything that is not a zombie: a bit under vanilla's tools of the same tier. */
    float plainDamage() { return Math.max(3f, family.damage.get(tier) * 0.45f); }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().location().equals(AlekseysHordes.id("kits")))
                for (Weapon w : values()) event.accept(w.item(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        });
    }
}
