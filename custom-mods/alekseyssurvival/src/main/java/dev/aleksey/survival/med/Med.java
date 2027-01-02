package dev.aleksey.survival.med;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalConfig.MedNumbers;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.bars.Stress;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.Down;
import dev.aleksey.survival.body.Hearts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Every medicine, by the H tier it can be made at (balancing.md, section 8). Each is one row of what it does; the
 * amounts here are the defaults of SurvivalConfig [medicine]. From the hand it goes where it is needed most;
 * the body tab can name a part, which then comes first.
 *
 * <p>Waiting for the disease control campus and its herbs: NERVE_INJECTOR (60 stress, 20 minutes; its icon is
 * calming_injector in the art bank), and new recipes for the antiviral injector, bone knit serum and combat stim.
 */
public enum Med {
    BANDAGE("bandage", 0, 50, new Row().light(1).parts(6)),
    TOURNIQUET("tourniquet", 0, 50, new Row().tieOff()),
    SPLINT("splint", 0, 100, new Row().bones(1).still()),
    ANTISEPTIC("antiseptic", 0, 50, new Row().infection(8, 3).parts(2).burns(1)),
    PAINKILLERS("painkillers", 0, 40, new Row().pain(300)),
    HERBAL_SALVE("herbal_salve", 1, 40, new Row().burns(1).light(1).parts(8)),
    HERBAL_ANTIBIOTICS("herbal_antibiotics", 1, 50, new Row().infection(25, 5)),
    POPPY_TEA("poppy_tea", 1, 50, new Row().pain(120).relaxes()),
    STERILE_GAUZE("sterile_gauze", 2, 40, new Row().any(1).parts(10)),
    WOUND_GEL("wound_gel", 2, 50, new Row().burns(7).light(7).parts(20)),
    ANTIBIOTICS("antibiotics", 2, 40, new Row().infection(50, 10)),
    CALMING_DROPS("calming_drops", 2, 30, new Row().stress(25, 10)),
    MORPHINE("morphine", 2, 30, new Row().pain(900).hearts(4)),
    SALINE("saline", 2, 100, new Row().hearts(10)),
    PLASTER_CAST("plaster_cast", 3, 80, new Row().bones(1).parts(10).still()),
    MEDKIT("medkit", 3, 70, new Row().burns(7).light(7).any(1).parts(40).hearts(4)),
    SURGICAL_KIT("surgical_kit", 3, 120, new Row().restores().still()),
    HEMOSTATIC_DRESSING("hemostatic_dressing", 4, 30, new Row().any(7).parts(12)),
    ANTIVIRAL_INJECTOR("antiviral_injector", 4, 25, new Row().infection(100, 20)),
    BONE_KNIT_SERUM("bone_knit_serum", 4, 25, new Row().bones(7)),
    /** Also gets you, or a friend, up from the ground. */
    COMBAT_STIM("combat_stim", 5, 16, new Row().burns(7).any(7).parts(80).hearts(12).pain(90));

    private static final class Row {
        int light, any, tieOff, bones, burns, parts, hearts, pain, infection, stress, wait;
        boolean restores, relaxes, still;

        Row light(int count) { light = count; return this; }
        Row any(int count) { any = count; return this; }
        Row tieOff() { tieOff = 1; return this; }
        Row bones(int count) { bones = count; return this; }
        Row burns(int count) { burns = count; return this; }
        Row parts(int hp) { parts = hp; return this; }
        Row hearts(int hp) { hearts = hp; return this; }
        Row pain(int seconds) { pain = seconds; return this; }
        Row infection(int points, int minutes) { infection = points; wait = minutes; return this; }
        Row stress(int points, int minutes) { stress = points; wait = minutes; return this; }
        Row restores() { restores = true; return this; }
        Row relaxes() { relaxes = true; return this; }
        Row still() { still = true; return this; }
    }

    public final String id;
    public final int tier, ticks;
    /** Defaults for the config. */
    public final int parts, hearts, pain, infection, stress, wait;
    /** Cannot walk while using it. */
    public final boolean still;
    private final Row row;

    Med(String id, int tier, int ticks, Row row) {
        this.id = id;
        this.tier = tier;
        this.ticks = ticks;
        this.row = row;
        parts = row.parts;
        hearts = row.hearts;
        pain = row.pain;
        infection = row.infection;
        stress = row.stress;
        wait = row.wait;
        still = row.still;
    }

    private MedNumbers numbers() { return SurvivalConfig.MEDS.get(this); }

    public int useTicks() { return Math.max(1, (int) (SurvivalConfig.get(numbers().seconds()) * 20)); }

    /** Null when it would do something, else the reason why not: "wait" or "nothing". */
    public String refusal(ServerPlayer p) {
        Body b = Body.of(p);
        if (!Body.tracks(p)) return "creative";
        if (b.waits.containsKey(id)) return "wait";
        if (this == COMBAT_STIM && b.down()) return null;
        MedNumbers n = numbers();
        boolean helps = row.light > 0 && b.bleeds(Body.LIGHT) || row.any > 0 && b.bleeding() || row.tieOff > 0 && b.bleeds(Body.HEAVY)
                || row.bones > 0 && b.broken() || row.burns > 0 && b.burned() || row.restores && b.lost()
                || SurvivalConfig.get(n.parts()) > 0 && b.hurt()
                || SurvivalConfig.get(n.hearts()) > 0 && p.getHealth() < Hearts.limit(p, b) - 0.5f
                || SurvivalConfig.get(n.pain()) > 0 && (b.concussion > 0 || b.painkiller < 200 && (b.trouble() || b.pain >= 1))
                || SurvivalConfig.get(n.infection()) > 0 && b.infection >= 1
                || SurvivalConfig.get(n.stress()) > 0 && b.stress >= 1 || row.relaxes && b.stress >= 1;
        return helps ? null : "nothing";
    }

    /** Body.first, if set, is the part it starts with. */
    public void apply(ServerPlayer p) {
        Body b = Body.of(p);
        MedNumbers n = numbers();
        if (row.any > 0) b.stopBleeds(Body.HEAVY, row.any);
        if (row.light > 0) b.stopBleeds(Body.LIGHT, row.light);
        if (row.tieOff > 0) b.tieOff(row.tieOff);
        if (row.bones > 0) b.mendBones(row.bones);
        if (row.burns > 0) b.coolBurns(row.burns);
        if (row.restores) b.restore(1, SurvivalConfig.SURGERY_SHARE.get().floatValue());
        b.healWorst((float) SurvivalConfig.get(n.parts()));
        b.painkiller = Math.max(b.painkiller, (int) (SurvivalConfig.get(n.pain()) * 20));
        if (SurvivalConfig.get(n.pain()) > 0) b.concussion = 0;
        if (SurvivalConfig.get(n.infection()) > 0) Infection.cure(p, (float) SurvivalConfig.get(n.infection()));
        if (SurvivalConfig.get(n.stress()) > 0) Stress.add(p, (float) -SurvivalConfig.get(n.stress()));
        if (row.relaxes) Stress.relax(p, 30 * 20);
        if (this == COMBAT_STIM) {
            if (b.down()) Down.standUp(p, b, SurvivalConfig.UP_HP.get().floatValue());
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15 * 20, 0));
        }
        float hearts = (float) SurvivalConfig.get(n.hearts());
        if (hearts > 0) p.heal(hearts);
        int wait = (int) (SurvivalConfig.get(n.waitMinutes()) * 1200);
        if (wait > 0) {
            b.waits.put(id, wait);
            p.getCooldowns().addCooldown(MedItems.MEDS.get(this).get(), wait);
        }
    }
}
