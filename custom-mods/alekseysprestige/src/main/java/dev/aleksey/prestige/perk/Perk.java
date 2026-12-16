package dev.aleksey.prestige.perk;

/** The shop's perks. First guesses for names, prices and sizes; tune after playing. */
public enum Perk {
    XP_BOOST("Quick Learner", "+10% prestige XP per level", Tab.INCOME, new int[] {1, 2, 3, 4, 5}),
    PAYOUT("Big Payout", "+10% prestige points from each prestige, per level", Tab.INCOME, new int[] {2, 4, 6, 8, 10}),
    TOOLBOX("Toolbox", "Start each run with tools: stone, then iron, then iron and food", Tab.OUTFITTER, new int[] {1, 2, 3}),
    SEED_BAG("Seed Bag", "Start each run with saplings, bone meal and seeds", Tab.OUTFITTER, new int[] {1, 2, 3});

    public enum Tab {
        INCOME("Income"), OUTFITTER("Outfitter");
        public final String label;
        Tab(String label) { this.label = label; }
    }

    public final String displayName;
    public final String description;
    public final Tab tab;
    private final int[] costs;

    Perk(String displayName, String description, Tab tab, int[] costs) {
        this.displayName = displayName;
        this.description = description;
        this.tab = tab;
        this.costs = costs;
    }

    public int maxLevel() {
        return costs.length;
    }

    /** Price of the next level when the perk is at {@code level}. Only valid below maxLevel. */
    public int costOfNext(int level) {
        return costs[level];
    }
}
