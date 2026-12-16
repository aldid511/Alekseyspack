package dev.aleksey.hordes.kit;

import com.mojang.brigadier.StringReader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

/** Dev combat kits, tiers 1-5. Stacks are written like /give arguments and skipped if a mod is missing. */
public final class Kits {
    public static final int MAX_TIER = 5;

    private Kits() {}

    private static final String ARMOR_ENCH_4 =
            "[enchantments={levels:{\"minecraft:protection\":4,\"minecraft:unbreaking\":3}}]";
    private static final String ARMOR_ENCH_2 = "[enchantments={levels:{\"minecraft:protection\":2}}]";

    private static String gun(String id, String mode, int mag, String... atts) {
        StringBuilder sb = new StringBuilder("tacz:modern_kinetic_gun[custom_data={GunId:\"tacz:" + id
                + "\",GunFireMode:\"" + mode + "\",GunCurrentAmmoCount:" + mag + ",HasBulletInBarrel:1b");
        // atts are "TYPE=attachment_id", e.g. "SCOPE=scope_acog_ta31"; stored as a full item stack per slot
        for (String a : atts) {
            String[] kv = a.split("=");
            sb.append(",Attachment").append(kv[0]).append(":{id:\"tacz:attachment\",count:1,components:{\"minecraft:custom_data\":{AttachmentId:\"tacz:")
                    .append(kv[1]).append("\"}}}");
        }
        return sb.append("}]").toString();
    }

    private static String ammo(String id) { return "tacz:ammo[custom_data={AmmoId:\"tacz:" + id + "\"}]"; }

    private static String attach(String id) {
        return "tacz:attachment[custom_data={AttachmentId:\"tacz:" + id + "\"}]";
    }

    /** Armor, head to feet, as item ids plus component text. */
    public static List<String> armor(int tier) {
        String mat = tier <= 1 ? "iron" : tier == 2 ? "iron" : tier == 3 ? "diamond" : "netherite";
        String ench = tier >= 5 ? ARMOR_ENCH_4 : tier >= 2 ? ARMOR_ENCH_2 : "";
        return List.of("minecraft:" + mat + "_helmet" + ench, "minecraft:" + mat + "_chestplate" + ench,
                "minecraft:" + mat + "_leggings" + ench, "minecraft:" + mat + "_boots" + ench);
    }

    /** Spare magazines per gun: T1 1, T2-3 2, T4-5 3 (4 would be too much for a test fight). */
    private static int spare(int tier) { return tier <= 1 ? 1 : tier <= 3 ? 2 : 3; }

    /** Each entry is {item string, count}. Counts above 64 are split into stacks. */
    public static List<Object[]> items(int tier) {
        List<Object[]> l = new ArrayList<>();
        l.add(new Object[] {tier >= 4 ? "minecraft:netherite_sword" : "minecraft:diamond_sword", 1});
        l.add(new Object[] {"minecraft:shield", 1});
        // Guns and ammo
        l.add(new Object[] {tier >= 5 ? gun("glock_17", "SEMI", 30, "SCOPE=sight_rmr_dot", "MUZZLE=muzzle_silencer_wraith",
                "LASER=laser_compact", "EXTENDED_MAG=light_extended_mag_3")
                : tier >= 3 ? gun("glock_17", "SEMI", 17, "SCOPE=sight_rmr_dot", "LASER=laser_compact")
                : gun("glock_17", "SEMI", 17), 1});
        l.add(new Object[] {ammo("9mm"), spare(tier) * (tier >= 5 ? 30 : 17)});
        if (tier >= 2) {
            l.add(new Object[] {tier >= 5 ? gun("ak47", "AUTO", 40, "SCOPE=scope_acog_ta31", "MUZZLE=muzzle_brake_cyclone_d2",
                    "STOCK=stock_m4ss", "EXTENDED_MAG=extended_mag_3")
                    : tier >= 3 ? gun("ak47", "AUTO", 30, "SCOPE=scope_acog_ta31", "MUZZLE=muzzle_brake_cyclone_d2")
                    : gun("ak47", "AUTO", 30), 1});
            l.add(new Object[] {ammo("762x39"), spare(tier) * (tier >= 5 ? 40 : 30)});
        }
        if (tier >= 3) {
            l.add(new Object[] {tier >= 4 ? gun("p90", "AUTO", 50, "SCOPE=sight_t2", "MUZZLE=muzzle_silencer_phantom_s1",
                    "LASER=laser_compact", "EXTENDED_MAG=ammo_mod_hp") : gun("p90", "AUTO", 50), 1});
            l.add(new Object[] {ammo("57x28"), spare(tier) * 50});
        }
        if (tier >= 4) {
            l.add(new Object[] {tier >= 5 ? gun("m107", "SEMI", 20, "SCOPE=scope_mk5hd", "MUZZLE=muzzle_silencer_vulture",
                    "EXTENDED_MAG=sniper_extended_mag_3") : gun("m107", "SEMI", 10, "SCOPE=scope_standard_8x"), 1});
            l.add(new Object[] {ammo("50bmg"), spare(tier) * (tier >= 5 ? 20 : 10)});
        }
        // Medical (Triage)
        l.add(new Object[] {"triage:bandage", 4 * tier});
        l.add(new Object[] {"triage:painkillers", 2 * tier});
        l.add(new Object[] {"triage:splint", Math.max(2, tier + 1)});
        l.add(new Object[] {"triage:antiseptic", tier + 1});
        if (tier >= 2) {
            l.add(new Object[] {"triage:tourniquet", tier});
            l.add(new Object[] {"triage:antibiotics", 2 * tier});
            l.add(new Object[] {"triage:medkit", tier - 1});
        }
        if (tier >= 3) {
            l.add(new Object[] {"triage:morphine", tier - 1});
            l.add(new Object[] {"triage:epinephrine", tier - 1});
            l.add(new Object[] {"triage:burn_salve", tier});
        }
        if (tier >= 4) {
            l.add(new Object[] {"triage:decompression_needle", 2});
            l.add(new Object[] {"triage:saline", 2});
            l.add(new Object[] {"triage:naloxone", 1});
            l.add(new Object[] {"triage:anaesthetic", 2});
            l.add(new Object[] {"triage:surgical_kit", 1});
        }
        if (tier >= 5) {
            l.add(new Object[] {"triage:blood_bag_filled", 2});
            l.add(new Object[] {"alekseyshordes:panacea_injector", 3});
        }
        l.add(new Object[] {"triage:water_flask", 2});
        // Food, utility, repair
        l.add(new Object[] {tier >= 3 ? "minecraft:golden_carrot" : "minecraft:cooked_beef", 64});
        l.add(new Object[] {"minecraft:cobblestone", 64 * Math.min(tier, 3)});
        l.add(new Object[] {"alekseyshordes:" + new String[] {"basic", "basic", "reinforced", "heavy",
                "military"}[tier - 1] + "_repair_kit", tier >= 4 ? 2 : 1});
        return l;
    }

    public static final String[] MEDS = {"bandage", "tourniquet", "splint", "medkit", "surgical_kit", "painkillers",
            "antiseptic", "burn_salve", "antibiotics", "worming", "morphine", "epinephrine", "naloxone", "anaesthetic",
            "saline", "blood_bag", "decompression_needle", "anticoagulant", "antipsychotic", "bracelet", "heat_pack",
            "cooling_cloth", "rehydration_salts", "salts_flask", "water_flask", "thermometer", "stethoscope",
            "triage_tag", "bandage_scissors", "forceps", "bone_saw"};
    public static final String[] GUNS = {"glock_17", "cz75", "m1911", "deagle", "m9a4", "uzi", "ump45", "p90",
            "hk_mp5a5", "hk_mp7a1", "vector45", "ak47", "ak74m", "m4a1", "hk416d", "scar_h", "scar_l", "aug", "g36k",
            "mk14", "m249", "rpk", "pkm", "m870", "spas_12", "aa12", "m107", "m95", "m700", "svd", "kar98", "rpg7"};
    public static final String[] AMMO = {"9mm", "45acp", "57x28", "46x30", "556x45", "762x39", "545x39", "308",
            "762x54", "50bmg", "12g", "338", "357mag", "40mm", "rpg_rocket"};
    public static final String[] MAGS = {"extended_mag_1", "extended_mag_2", "extended_mag_3", "light_extended_mag_3",
            "sniper_extended_mag_3", "shotgun_extended_mag_3", "scope_acog_ta31", "scope_elcan_4x",
            "scope_standard_8x", "sight_t2", "sight_rmr_dot", "muzzle_silencer_ursus", "grip_magpul_afg",
            "laser_peq15", "ammo_mod_hp", "ammo_mod_fmj", "ammo_mod_he", "ammo_mod_i"};

    public static List<String> gunSpecs() {
        List<String> l = new ArrayList<>();
        for (String g : GUNS) l.add(gun(g, "AUTO", 30));
        for (String a : AMMO) l.add(ammo(a));
        for (String a : MAGS) l.add(attach(a));
        return l;
    }

    public static ItemStack parse(HolderLookup.Provider reg, String spec, int count) {
        try {
            ItemParser.ItemResult r = new ItemParser(reg).parse(new StringReader(spec));
            return new ItemStack(r.item(), count, r.components());
        } catch (Exception e) {
            return ItemStack.EMPTY; // mod not installed or syntax changed
        }
    }

    private static final net.minecraft.world.entity.EquipmentSlot[] SLOTS = {
            net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};

    /** Fixed slot for the kit layout (hotbar 0-8, main inventory 9-35), or -1 to put it anywhere. */
    private static int slotFor(String spec) {
        if (spec.contains("tacz:ak47\"")) return 0;
        if (spec.contains("tacz:m107\"")) return 1;
        if (spec.contains("tacz:p90\"")) return 2;
        if (spec.contains("tacz:glock_17\"")) return 3;
        if (spec.startsWith("triage:bandage")) return 4;
        if (spec.contains("_repair_kit")) return 5;
        if (spec.contains("panacea")) return 6;
        if (spec.startsWith("triage:medkit")) return 7;
        if (spec.contains("golden_carrot") || spec.contains("cooked_beef")) return 8;
        if (spec.endsWith("_sword")) return 15;
        return -1;
    }

    private static void give(net.minecraft.server.level.ServerPlayer sp, ItemStack s) {
        if (!sp.getInventory().add(s)) sp.drop(s, false);
    }

    /** Equips the tier's armor (old armor goes to the inventory) and, if asked, fills the inventory. */
    public static void apply(net.minecraft.server.level.ServerPlayer sp, int tier, boolean everything) {
        HolderLookup.Provider reg = sp.level().registryAccess();
        List<String> armor = armor(tier);
        for (int i = 0; i < 4; i++) {
            ItemStack a = parse(reg, armor.get(i), 1);
            if (a.isEmpty()) continue;
            ItemStack old = sp.getItemBySlot(SLOTS[i]).copy();
            sp.setItemSlot(SLOTS[i], a);
            if (!old.isEmpty()) give(sp, old);
        }
        if (!everything) return;
        for (Object[] e : items(tier)) {
            int left = (Integer) e[1];
            ItemStack proto = parse(reg, (String) e[0], 1);
            if (proto.isEmpty()) continue;
            if (((String) e[0]).equals("minecraft:shield")) {
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, proto.copy());
                continue;
            }
            int slot = slotFor((String) e[0]);
            while (left > 0) {
                int n = Math.min(left, proto.getMaxStackSize());
                ItemStack part = proto.copyWithCount(n);
                if (slot >= 0 && sp.getInventory().items.get(slot).isEmpty()) {
                    sp.getInventory().items.set(slot, part);
                } else {
                    give(sp, part);
                }
                slot = -1;
                left -= n;
            }
        }
    }
}
