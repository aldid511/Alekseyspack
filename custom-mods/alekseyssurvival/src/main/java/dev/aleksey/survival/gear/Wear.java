package dev.aleksey.survival.gear;

/**
 * Every piece of clothing and every backpack, one row each: a new one is a row here, an icon in textures/item and a skin in
 * textures/clothes (scripts/gen-clothes.py makes both from the art bank). Numbers are first guesses from the plan.
 */
public enum Wear {
    BEANIE(Place.HEAD, 0, 0.1f, new Row().stops(3, 15, 60)),
    BALL_CAP(Place.HEAD, 0, 0.1f, new Row().stops(2, 10, 50)),

    T_SHIRT(Place.TOP, 0, 0.2f, new Row().slots(2).stops(2, 8, 50)),
    HOODIE(Place.TOP, 0, 0.6f, new Row().slots(4).stops(5, 20, 90)),
    DENIM_JACKET(Place.TOP, 1, 0.9f, new Row().slots(5).stops(10, 30, 140)),
    LEATHER_JACKET(Place.TOP, 1, 1.6f, new Row().slots(3).stops(20, 50, 220)),
    WORK_JACKET(Place.TOP, 1, 1.1f, new Row().slots(6).stops(8, 25, 160)),

    CHEST_RIG(Place.BODY, 1, 0.9f, new Row().grid(4, 2).stops(3, 10, 160)),

    SWEATPANTS(Place.PANTS, 0, 0.4f, new Row().slots(3).stops(3, 12, 70)),
    JEANS(Place.PANTS, 0, 0.7f, new Row().slots(4).stops(7, 25, 120)),
    CARGO_PANTS(Place.PANTS, 1, 0.8f, new Row().slots(6).stops(6, 25, 140)),

    WORK_GLOVES(Place.GLOVES, 0, 0.2f, new Row().stops(3, 15, 100).search(15)),
    LEATHER_GLOVES(Place.GLOVES, 1, 0.2f, new Row().stops(5, 20, 120).search(20)),

    SNEAKERS(Place.SHOES, 0, 0.6f, new Row().stops(2, 10, 100).speed(3)),
    HIKING_BOOTS(Place.SHOES, 1, 1.2f, new Row().stops(6, 25, 200).speed(1)),

    SCHOOL_BAG(Place.BACK, 0, 0.6f, new Row().grid(3, 3)),
    DUFFEL(Place.BACK, 1, 1.2f, new Row().grid(6, 4).rifles(1).speed(-5)),
    DAYPACK(Place.BACK, 1, 0.9f, new Row().grid(6, 3)),
    TOURIST_PACK(Place.BACK, 2, 1.8f, new Row().grid(6, 4).rifles(1)),
    ASSAULT_PACK(Place.BACK, 3, 1.5f, new Row().grid(6, 5).rifles(1)),
    FIELD_PACK(Place.BACK, 5, 2.4f, new Row().grid(9, 5).rifles(2));

    private static final class Row {
        int slots, width, height, rifles, damage, wounds, durability, search, speed;

        /** Main inventory slots it opens: tops the row above the open one, pants the row above that. */
        Row slots(int n) { slots = n; return this; }
        Row grid(int w, int h) { width = w; height = h; return this; }
        Row rifles(int n) { rifles = n; return this; }
        /** Percent of the damage, percent of bleeds and infection, and how many hits it lasts. */
        Row stops(int damage, int wounds, int durability) { this.damage = damage; this.wounds = wounds; this.durability = durability; return this; }
        Row search(int percent) { search = percent; return this; }
        Row speed(int percent) { speed = percent; return this; }
    }

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public final Place place;
    public final int tier, slots, gridWidth, gridHeight, rifles, damage, wounds, durability, search, speed;
    public final float kg;

    Wear(Place place, int tier, float kg, Row row) {
        this.place = place;
        this.tier = tier;
        this.kg = kg;
        slots = row.slots;
        gridWidth = row.width;
        gridHeight = row.height;
        rifles = row.rifles;
        damage = row.damage;
        wounds = row.wounds;
        durability = row.durability;
        search = row.search;
        speed = row.speed;
    }
}
