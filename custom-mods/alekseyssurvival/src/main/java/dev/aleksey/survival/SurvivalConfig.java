package dev.aleksey.survival;

import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.med.Med;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Every number of the body, the bars and the medicines (config/alekseyssurvival.toml). Read live, on the server. HP: 2 = one heart. */
public final class SurvivalConfig {
    public static final ModConfigSpec SPEC;

    public static final Map<BodyPart, DoubleValue> PART_HP = new EnumMap<>(BodyPart.class);
    public static final DoubleValue LIMB_SHARE, PART_REGEN, SLEEP_HEAL, SLEEP_RESTORES, LOST_STOMACH_HUNGER, LIMP, LIMP_COST, LIMP_FLOOR, ARM_SWING, ARM_MINING, PAIN_LEFT;
    public static final IntValue CALM_SECONDS;
    public static final DoubleValue HEART_REGEN, WELL_FED, HUNGRY, REGEN_FOOD;

    public static final DoubleValue ORDINARY_ARMOR, OWN_TIER, LIGHT_CHANCE, HEAVY_CHANCE, HEAVY_ZOMBIE_CHANCE, HEAVY_FROM, LOW_BLEED, HEAVY_DRAIN, HEAVY_PART_DRAIN;
    public static final IntValue LIGHT_CLOSES;
    public static final IntValue HEAVY_FROM_TIER, CONCUSSION_SECONDS, ACID_SECONDS, ACID_CLOTHES, BURN_MINUTES;
    public static final DoubleValue ARM_BREAK, ARM_WEAK, CONCUSSION_CHANCE, CONCUSSION_BLAST, ACID_PART, ACID_HEARTS, ACID_ARMOR;
    public static final DoubleValue PAIN_LOST, PAIN_BROKEN, PAIN_ACID, PAIN_BURN, PAIN_EBB;
    public static final DoubleValue FALL_FROM, FALL_CHANCE, FALL_PER_BLOCK, FALL_BOOTS;

    public static final BooleanValue DOWN_ENABLED;
    public static final IntValue DOWN_SECONDS, REVIVE_SECONDS, SOLO_CLEAR, SOLO_COOLDOWN;
    public static final DoubleValue DOWN_HP, UP_HP;

    public static final BooleanValue STRESS_ENABLED;
    public static final DoubleValue STRESS_SPRINT, STRESS_FIGHT, STRESS_DARK, STRESS_NIGHT, STRESS_JUMP, CALM_REST, CALM_SIT, CALM_ITEM, CALM_BOOST, CALM_LIGHT, CALM_SLEEP;
    public static final IntValue LIGHT_RANGE, HOT_MEAL, HOT_MEAL_SECONDS, SPRINT_SECONDS, SPRINT_REST, NICOTINE_LIMIT, ALCOHOL_LIMIT, DOSE_MINUTES;
    public static final DoubleValue STRESS_REGEN, STRESS_WEAK;
    public static final IntValue NIGHT_STRESS_CAP, PASS_OUT_AT, WAKE_STRESS, HORDE_WITHIN, HORDE_DISTANCE;
    public static final DoubleValue WAKE_HEALTH;

    public static final BooleanValue INFECTION_ENABLED;
    public static final IntValue INFECTION_FROM_DAY, TURN_MINUTES;
    public static final DoubleValue INFECT_REGULAR, INFECT_BLIGHTED, IMMUNE, IMMUNE_LIGHT;

    /** Per medicine; only the numbers it has are in the file. */
    public record MedNumbers(DoubleValue seconds, DoubleValue parts, DoubleValue hearts, DoubleValue pain, DoubleValue infection, DoubleValue stress, DoubleValue waitMinutes) {}
    public static final Map<Med, MedNumbers> MEDS = new EnumMap<>(Med.class);
    public static final DoubleValue SURGERY_SHARE;

    public static final BooleanValue CLOSED_SLOTS, FULL_IN_CLOTHES, ITEM_MENU, GUNS_WEIGH, WEIGHT_SHOWN;
    public static final DoubleValue MOST_STOPPED, TIER_BEHIND;
    public static final DoubleValue MEDIUM_KG, HEAVY_KG, OVERLOADED_KG, MEDIUM_SLOW, HEAVY_SLOW, HEAVY_HUNGER;

    public static final BooleanValue BODIES, GEAR_LIES, PILES, BLASTS_DROP_NOTHING;
    public static final IntValue MAX_BODIES, BODY_MINUTES, CLOTHES_MINUTES, FULL_BAG_DAYS, PILE_SECONDS, JUNK_DAYS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Hearts and body parts. HP numbers: 2 = one heart").push("body");
        double[] hp = {12, 35, 25, 16, 16, 20, 20};
        for (BodyPart part : BodyPart.values()) PART_HP.put(part, b.defineInRange(part.id + "HP", hp[part.ordinal()], 1, 1000));
        LIMB_SHARE = num(b, "Share of a hit on an arm or leg that your hearts take, while that part is not lost", "limbHeartShare", 0.6, 0, 1);
        PART_REGEN = num(b, "HP each part gets back per minute, unless it is broken or lost", "partHealPerMinute", 1.5, 0, 100);
        SLEEP_HEAL = num(b, "Share of its HP each part gets back from a night's sleep, unless lost", "sleepHealShare", 0.3, 0, 1);
        SLEEP_RESTORES = num(b, "Share at which a night's sleep brings lost parts back; 0 = only surgery and the field hospital do", "sleepRestoresLostAt", 0, 0, 1);
        LOST_STOMACH_HUNGER = num(b, "How much faster you get hungry with a lost stomach; less when it is only broken or badly hurt", "lostStomachHunger", 4, 1, 20);
        b.comment("Injuries count by how bad they are: a lost part in full, a broken one 0.75 of it, a badly hurt one (under half its HP) 0.4; a second bad limb adds a third of its own");
        LIMP = num(b, "How much slower you walk with a lost leg", "legSlowdown", 0.4, 0, 0.7);
        LIMP_COST = num(b, "HP that sprinting on a broken or lost leg costs every 3 seconds; painkillers stop it", "limpSprintCost", 1, 0, 20);
        LIMP_FLOOR = num(b, "The limp never takes you below this many HP", "limpFloor", 2, 0, 20);
        ARM_SWING = num(b, "How much slower you swing with a lost arm", "armSwing", 0.35, 0, 0.7);
        ARM_MINING = num(b, "How much slower you mine with a lost arm", "armMining", 0.5, 0, 0.7);
        PAIN_LEFT = num(b, "Share of the slowdown from arms and legs that is left with painkillers; shaking stops completely", "slowdownWithPainkillers", 0.35, 0, 1);
        b.pop();

        b.comment("How hearts come back on their own").push("hearts");
        CALM_SECONDS = whole(b, "Seconds without being hit before they do", "calmSeconds", 10, 0, 600);
        HEART_REGEN = num(b, "HP per second", "perSecond", 0.25, 0, 20);
        WELL_FED = num(b, "Times this with 14 food or more", "wellFed", 2, 0, 10);
        HUNGRY = num(b, "Times this with 6 food or less", "hungry", 0.5, 0, 10);
        REGEN_FOOD = num(b, "Exhaustion per HP (4 = half a drumstick)", "exhaustionPerHP", 2, 0, 20);
        b.pop();

        b.comment("Bleeding and broken bones. Armor first decides if a zombie's hit gets through at all").push("injuries");
        ORDINARY_ARMOR = num(b, "Chance that a hit gets through ordinary armor (bare skin: always)", "throughOrdinaryArmor", 0.6, 0, 1);
        OWN_TIER = num(b, "Chance that it gets through military armor of the zombie's own tier; doubles for each tier behind", "throughOwnTier", 0.1, 0, 1);
        LIGHT_CHANCE = num(b, "Chance of a light bleed from a hit that gets through", "lightBleedChance", 0.35, 0, 1);
        HEAVY_CHANCE = num(b, "Chance of a heavy bleed from a hit of heavyFrom HP or more", "heavyBleedChance", 0.12, 0, 1);
        HEAVY_ZOMBIE_CHANCE = num(b, "Chance of a heavy bleed from a heavy zombie (entity tag alekseyssurvival:heavy_hitters)", "heavyZombieBleedChance", 0.25, 0, 1);
        HEAVY_FROM = num(b, "See heavyBleedChance", "heavyFrom", 9, 1, 1000);
        LOW_BLEED = num(b, "Times this for den zombies and anything tagged low_bleed: they hit hard, but bleed you less", "denBleedFactor", 0.4, 0, 1);
        HEAVY_DRAIN = num(b, "HP a heavy bleed takes per second", "heavyBleedPerSecond", 0.2, 0, 20);
        HEAVY_PART_DRAIN = num(b, "HP it takes per second from the part that bleeds, down to the last one: bleeding alone never costs you the part", "heavyBleedPartPerSecond", 0.3, 0, 20);
        LIGHT_CLOSES = whole(b, "Seconds until a light bleed closes by itself, 0 = never", "lightBleedClosesAfter", 180, 0, 36000);
        FALL_FROM = num(b, "Fall in blocks from which a leg can break", "breakFallFrom", 5, 1, 256);
        FALL_CHANCE = num(b, "Chance at that height", "breakChance", 0.25, 0, 1);
        FALL_PER_BLOCK = num(b, "More chance per block above it", "breakChancePerBlock", 0.1, 0, 1);
        FALL_BOOTS = num(b, "Times this with any boots on", "breakChanceWithBoots", 0.5, 0, 1);
        b.pop();

        b.comment("Broken arms, concussions, acid burns and pain. A heavy hit is one from a heavy zombie or of heavyFrom HP or more; den zombies cause fewer, as with bleeding").push("heavyInjuries");
        HEAVY_FROM_TIER = whole(b, "Zombies break arms and cause concussions from this H tier on; bosses always do", "fromTier", 3, 0, 10);
        ARM_BREAK = num(b, "Chance that a heavy hit on an arm that gets through breaks it", "armBreakChance", 0.3, 0, 1);
        ARM_WEAK = num(b, "How much weaker you hit with a lost arm; a broken one counts 0.75 of it", "armWeaker", 0.35, 0, 0.7);
        CONCUSSION_CHANCE = num(b, "Chance of a concussion from a heavy hit to the head that gets through", "concussionChance", 0.6, 0, 1);
        CONCUSSION_BLAST = num(b, "HP of damage from which a blast causes one too, unless a helmet keeps it off", "concussionBlastFrom", 8, 1, 1000);
        CONCUSSION_SECONDS = whole(b, "How long it lasts; half with painkillers in you, and taking some ends it. 0 = never happens", "concussionSeconds", 20, 0, 600);
        ACID_SECONDS = whole(b, "Seconds acid eats at bare skin; half under clothes or armor. Water washes it off. 0 = never happens", "acidSeconds", 4, 0, 60);
        ACID_PART = num(b, "HP it takes per second from the part, never the last one", "acidPartPerSecond", 1.5, 0, 20);
        ACID_HEARTS = num(b, "HP it takes per second from your hearts, never the last one", "acidHeartsPerSecond", 0.75, 0, 20);
        ACID_ARMOR = num(b, "Share of its durability that armor over the part loses", "acidEatsArmor", 0.06, 0, 1);
        ACID_CLOTHES = whole(b, "Hits' worth of wear on clothes over the part", "acidEatsClothes", 5, 0, 100);
        BURN_MINUTES = whole(b, "Minutes until the burn it leaves is gone without treatment; the part does not heal until then", "burnMinutes", 5, 0, 1000);
        PAIN_LOST = num(b, "Pain, 0 to 100, from each lost part", "painLost", 45, 0, 100);
        PAIN_BROKEN = num(b, "From each broken bone", "painBroken", 35, 0, 100);
        PAIN_ACID = num(b, "From acid while it eats", "painAcid", 50, 0, 100);
        PAIN_BURN = num(b, "From the burn it leaves", "painBurn", 20, 0, 100);
        PAIN_EBB = num(b, "Points a second it falls once the injury is treated", "painEbb", 2, 0.01, 100);
        b.pop();

        b.comment("At 0 hearts you are knocked down instead of dying").push("knockedDown");
        DOWN_ENABLED = b.define("enabled", true);
        DOWN_SECONDS = whole(b, "Seconds until you die", "seconds", 30, 1, 600);
        DOWN_HP = num(b, "HP you have on the ground; when it is gone you die", "health", 6, 1, 100);
        REVIVE_SECONDS = whole(b, "Seconds a friend has to hold right-click on you", "reviveSeconds", 5, 1, 60);
        UP_HP = num(b, "HP you get up with", "getUpHealth", 6, 1, 100);
        SOLO_CLEAR = whole(b, "You get up by yourself if no monster is within this many blocks when the time ends", "aloneBlocks", 8, 0, 64);
        SOLO_COOLDOWN = whole(b, "Minutes before that works again", "aloneAgainMinutes", 10, 0, 1000);
        b.pop();

        b.comment("Stress, 0 to 120. Amounts are points per minute unless they say otherwise").push("stress");
        STRESS_ENABLED = b.define("enabled", true);
        STRESS_SPRINT = num(b, "Sprinting", "sprinting", 1, 0, 100);
        STRESS_FIGHT = num(b, "Fighting, until 10 seconds after the last hit", "fighting", 1.5, 0, 100);
        STRESS_DARK = num(b, "In the dark (light 4 or less) or with zombies within 10 blocks", "darkOrZombies", 0.5, 0, 100);
        STRESS_NIGHT = num(b, "Up at night (about 14000 to 23000) in the overworld, unless nobody can sleep", "upAtNight", 7, 0, 100);
        NIGHT_STRESS_CAP = whole(b, "Staying up never pushes the bar past this; other things still can", "upAtNightStopsAt", 100, 0, 120);
        STRESS_JUMP = num(b, "Points per jump", "jump", 0.05, 0, 10);
        CALM_REST = num(b, "Lost whenever nothing above is going on", "restingCalm", 0.5, 0, 100);
        CALM_SIT = num(b, "Lost while sitting", "sittingCalm", 4, 0, 100);
        CALM_ITEM = num(b, "Lost while Relaxed (cigarette, drink, hot meal), also in a fight", "relaxedCalm", 24, 0, 200);
        CALM_BOOST = num(b, "Times this when you also sit or are by a campfire", "relaxedByCampfire", 2, 1, 10);
        CALM_LIGHT = num(b, "Lost near your Home Block or a refractory, even while you work", "ownLightCalm", 3, 0, 100);
        LIGHT_RANGE = whole(b, "How many blocks that light reaches; also for the immune system", "ownLightRange", 32, 1, 256);
        CALM_SLEEP = num(b, "Points lost by a night's sleep", "sleep", 50, 0, 120);
        HOT_MEAL = whole(b, "Nutrition from which food counts as a hot meal", "hotMealFrom", 8, 1, 100);
        HOT_MEAL_SECONDS = whole(b, "Seconds of Relaxed from one", "hotMealCalmSeconds", 30, 0, 3600);
        STRESS_REGEN = num(b, "From 75: hearts come back this much as fast; from 100 not at all", "heartsFrom75", 0.75, 0, 1);
        SPRINT_SECONDS = whole(b, "From 100, or after too many cigarettes: seconds you can sprint in one go", "sprintSecondsFrom100", 10, 1, 600);
        SPRINT_REST = whole(b, "Seconds before you can sprint again", "sprintRestFrom100", 4, 0, 600);
        STRESS_WEAK = num(b, "From 100: how much weaker you hit", "weakerFrom100", 0.4, 0, 1);
        NICOTINE_LIMIT = whole(b, "Cigarettes in your body that are fine; one more makes you sick", "cigarettesAtOnce", 3, 1, 100);
        ALCOHOL_LIMIT = whole(b, "Drinks in your body that are fine; one more makes you drunk", "drinksAtOnce", 2, 1, 100);
        DOSE_MINUTES = whole(b, "Minutes until your body is rid of one cigarette or one drink", "minutesPerDose", 5, 1, 1000);
        b.pop();

        b.comment("At the top of the stress bar you pass out and wake up beside the nearest horde").push("passingOut");
        PASS_OUT_AT = whole(b, "Stress at which you pass out; 121 = never", "at", 120, 101, 121);
        WAKE_STRESS = whole(b, "Stress when you wake up", "stressAfter", 100, 0, 119);
        WAKE_HEALTH = num(b, "Share of your hearts when you wake up", "healthAfter", 0.5, 0.05, 1);
        HORDE_WITHIN = whole(b, "How far to look for a horde; if there is none, one gathers", "hordeWithin", 300, 16, 1000);
        HORDE_DISTANCE = whole(b, "Blocks between you and its first zombie", "hordeDistance", 8, 2, 64);
        b.pop();

        b.comment("Infection, 0 to 100").push("infection");
        INFECTION_ENABLED = b.define("enabled", true);
        INFECTION_FROM_DAY = whole(b, "First day of the world on which hits infect: time to grow the first cure", "fromDay", 4, 1, 1000);
        INFECT_REGULAR = num(b, "Points per hit that gets through from a regular zombie (entity tag alekseyssurvival:infects_a_little)", "regularHit", 2, 0, 100);
        INFECT_BLIGHTED = num(b, "The same from a blighted zombie (alekseyssurvival:infects)", "blightedHit", 5, 0, 100);
        IMMUNE = num(b, "Points your immune system takes off per minute; 3/4 of it from 50 stress, half from 75, a quarter from 100", "immunePerMinute", 0.5, 0, 100);
        IMMUNE_LIGHT = num(b, "Times this near your own light", "immuneNearLight", 2, 1, 100);
        TURN_MINUTES = whole(b, "Minutes at 100 until you die and rise", "turnMinutes", 5, 1, 120);
        b.pop();

        b.comment("Medicines. infectionOff and stressOff are points; after one you cannot take the same again for waitMinutes").push("medicine");
        SURGERY_SHARE = num(b, "Share of its HP a lost part has after surgery", "surgeryShare", 0.35, 0.01, 1);
        for (Med m : Med.values()) {
            b.push(m.id);
            MEDS.put(m, new MedNumbers(num(b, "Seconds to use", "seconds", m.ticks / 20.0, 0.1, 120), opt(b, "partHP", m.parts, 1000), opt(b, "heartHP", m.hearts, 1000),
                    opt(b, "painkillerSeconds", m.pain, 36000), opt(b, "infectionOff", m.infection, 100), opt(b, "stressOff", m.stress, 120), opt(b, "waitMinutes", m.wait, 1000)));
            b.pop();
        }
        b.pop();
        b.comment("Inventory").push("inventory");
        CLOSED_SLOTS = b.comment("You start with the hotbar and one row; clothes open the other two. False = all slots, as in vanilla").define("closedSlots", true);
        FULL_IN_CLOTHES = b.comment("Tops and pants with something in their pockets may go into other clothes, rigs and backpacks. Off, or storage would have no end; empty ones always may").define("fullClothesInClothes", false);
        ITEM_MENU = b.comment("Right-click on an item in a screen opens a list of what to do with it. Off: right-click takes half, as in Minecraft").define("itemMenu", true);
        GUNS_WEIGH = b.comment("Guns count as weight wherever you carry them. Everything else in the hotbar and main rows never does").define("gunsWeigh", true);
        WEIGHT_SHOWN = b.comment("Every item says what it weighs and how much room it takes. The numbers: config/alekseyssurvival-carry.json").define("weightInTooltips", true);
        MOST_STOPPED = num(b, "Most of a hit that clothes and armor can stop together. Single pieces: config/alekseyssurvival-gear.json", "mostStopped", 0.75, 0, 1);
        TIER_BEHIND = num(b, "Share of its protection a piece loses for every tier the attacker is ahead of it", "lostPerTierBehind", 0.25, 0, 1);
        MEDIUM_KG = num(b, "From this many kg on you are a little slower", "mediumKg", 25, 0, 10000);
        HEAVY_KG = num(b, "From this many kg on you are much slower and sprinting makes you hungry", "heavyKg", 45, 0, 10000);
        OVERLOADED_KG = num(b, "From this many kg on you cannot sprint", "overloadedKg", 70, 0, 10000);
        MEDIUM_SLOW = num(b, "How much slower with a medium load", "mediumSlowdown", 0.07, 0, 0.9);
        HEAVY_SLOW = num(b, "How much slower with a heavy load or more", "heavySlowdown", 0.2, 0, 0.9);
        HEAVY_HUNGER = num(b, "Extra exhaustion per second of sprinting with a heavy load", "heavyHunger", 0.3, 0, 10);
        b.pop();
        b.comment("What lies around in the world").push("world");
        BODIES = b.comment("The dead leave a body you search. False: their things fall to the ground").define("bodies", true);
        MAX_BODIES = whole(b, "Bodies per world at most; the oldest go first, never one with a player's things", "maxBodies", 60, 1, 1000);
        BODY_MINUTES = whole(b, "Minutes a body lies there, counted again from each time it is searched", "bodyMinutes", 10, 1, 1000);
        GEAR_LIES = b.comment("Dropped clothes and bags lie there as themselves, with what is in them. False: as items").define("droppedClothes", true);
        CLOTHES_MINUTES = whole(b, "Minutes until a dropped piece with nothing in it is gone", "emptyClothesMinutes", 20, 1, 100000);
        FULL_BAG_DAYS = whole(b, "Game days until one with something in it is gone; only counts while the place is loaded", "fullBagDays", 7, 1, 10000);
        PILES = b.comment("Loose items turn into piles").define("piles", true);
        PILE_SECONDS = whole(b, "Seconds an item has to lie still first", "pileSeconds", 15, 3, 250);
        JUNK_DAYS = whole(b, "Game days until a pile is gone in which nothing was dropped by a player", "junkPileDays", 3, 1, 10000);
        BLASTS_DROP_NOTHING = b.comment("Explosions drop no blocks; what players stored in chests ends up in piles").define("explosionsDropNothing", true);
        b.pop();
        SPEC = b.build();
    }

    private SurvivalConfig() {}

    private static DoubleValue num(ModConfigSpec.Builder b, String what, String key, double def, double min, double max) {
        return b.comment(what).defineInRange(key, def, min, max);
    }

    private static IntValue whole(ModConfigSpec.Builder b, String what, String key, int def, int min, int max) {
        return b.comment(what).defineInRange(key, def, min, max);
    }

    /** Null when this medicine does not do that at all. */
    private static DoubleValue opt(ModConfigSpec.Builder b, String key, double def, double max) {
        return def > 0 ? b.defineInRange(key, def, 0, max) : null;
    }

    public static double get(DoubleValue v) { return v == null ? 0 : v.get(); }
}
