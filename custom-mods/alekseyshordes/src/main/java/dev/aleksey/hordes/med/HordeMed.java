package dev.aleksey.hordes.med;

import dev.aleksey.hordes.infection.Infection;
import dev.aleksey.hordes.stress.Stress;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * The pack's own medicines, one per tier and ailment (plan document, "Medical, infection and stress"). Early ones are
 * hand-crafted from crops and treat one thing; late ones come out of Create and Mekanism lines and treat it everywhere
 * at once. What each one treats is also in its tooltip (lang key tooltip.alekseyshordes.med.&lt;id&gt;).
 */
public enum HordeMed {
    /** Light bleeding, small wounds. */
    HERBAL_SALVE("herbal_salve", 1, 40, false) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.hasBleed(TriageBody.LIGHT) || b.hurt(); }
        @Override void treat(ServerPlayer p, TriageBody b) { b.stopBleeds(TriageBody.LIGHT, 1); b.healWorst(8f); }
    },
    /** Zombie infection, but only early on; infected wounds. */
    HERBAL_ANTIBIOTICS("herbal_antibiotics", 1, 50, false) {
        @Override boolean needed(ServerPlayer p, @Nullable TriageBody b) {
            return Infection.early(p) || b != null && b.woundInfected();
        }
        @Override void treat(ServerPlayer p, TriageBody b) { b.cleanWounds(); }
        @Override void treatAlways(ServerPlayer p) { if (Infection.early(p)) Infection.cure(p); }
        @Override String refusal(ServerPlayer p) { return Infection.infected(p) ? "too_late" : "nothing"; }
    },
    /** Pain and a little stress. */
    POPPY_TEA("poppy_tea", 1, 50, false) {
        @Override boolean needed(ServerPlayer p, @Nullable TriageBody b) {
            return Stress.get(p) >= 1f || b != null && b.painkillerTicks() < 200 && (b.broken() || b.blacked() || b.hurt());
        }
        @Override void treat(ServerPlayer p, TriageBody b) { b.relievePain(60 * 20); }
        @Override void treatAlways(ServerPlayer p) { Stress.add(p, -12f); }
    },
    /** Any bleed on one part, and cleans infected wounds. */
    STERILE_GAUZE("sterile_gauze", 2, 40, false) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.worstBleed() > 0 || b.woundInfected(); }
        @Override void treat(ServerPlayer p, TriageBody b) { b.stopBleeds(ANY, 1); b.cleanWounds(); b.healWorst(8f); }
    },
    /** Every light bleed, and a good heal spread over the worst parts. */
    WOUND_GEL("wound_gel", 2, 50, false) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.hasBleed(TriageBody.LIGHT) || b.hurt(); }
        @Override void treat(ServerPlayer p, TriageBody b) { b.stopBleeds(TriageBody.LIGHT, 7); b.healWorst(20f); }
    },
    /** One broken bone anywhere, skull and ribs included (a splint only does arms and legs). You hold still. */
    PLASTER_CAST("plaster_cast", 3, 80, true) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.broken(); }
        @Override void treat(ServerPlayer p, TriageBody b) { b.mendBones(1); b.healWorst(6f); }
    },
    /** All bleeding on the whole body, and part of the blood already lost. */
    HEMOSTATIC_DRESSING("hemostatic_dressing", 4, 30, false) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.worstBleed() > 0 || b.bloodLoss() > 0.05f; }
        @Override void treat(ServerPlayer p, TriageBody b) { b.stopBleeds(ANY, 7); b.restoreBlood(0.35f); b.healWorst(12f); }
    },
    /** Zombie infection at any stage, fever and infected wounds; immune to new zombie infection for a while. */
    ANTIVIRAL_INJECTOR("antiviral_injector", 4, 25, false) {
        @Override boolean needed(ServerPlayer p, @Nullable TriageBody b) { return !Infection.immune(p); }
        @Override void treat(ServerPlayer p, TriageBody b) { b.cleanWounds(); b.cureFever(); }
        @Override void treatAlways(ServerPlayer p) { Infection.cure(p); Infection.immunize(p, 10 * 60 * 20); }
        @Override String refusal(ServerPlayer p) { return "immune"; }
    },
    /** Every broken bone at once, on the move. */
    BONE_KNIT_SERUM("bone_knit_serum", 4, 25, false) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.broken(); }
        @Override void treat(ServerPlayer p, TriageBody b) { b.mendBones(7); }
    },
    /** The panic button: big instant heal, all bleeding, pain and some stress. Blacked-out limbs still need surgery. */
    COMBAT_STIM("combat_stim", 5, 16, false) {
        @Override boolean needed(ServerPlayer p, TriageBody b) { return b.hurt() || b.worstBleed() > 0; }
        @Override void treat(ServerPlayer p, TriageBody b) { b.stopBleeds(ANY, 7); b.healEach(0.6f); b.relievePain(90 * 20); }
        @Override void treatAlways(ServerPlayer p) {
            Stress.add(p, -20f);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15 * 20, 0));
        }
    };

    private static final int ANY = Integer.MAX_VALUE;

    public final String id;
    /** H tier it is meant to be craftable at. */
    public final int tier;
    public final int useTicks;
    /** Cannot walk while using it (bones, like the splint). */
    public final boolean rooted;

    HordeMed(String id, int tier, int useTicks, boolean rooted) {
        this.id = id;
        this.tier = tier;
        this.useTicks = useTicks;
        this.rooted = rooted;
    }

    /** Whether there is anything for this to treat. The body is null only for meds that override {@link #needsBody}. */
    abstract boolean needed(ServerPlayer p, @Nullable TriageBody b);

    /** The part that works on Triage's body. */
    abstract void treat(ServerPlayer p, TriageBody b);

    /** The part that doesn't need Triage (infection, stress, potion effects). */
    void treatAlways(ServerPlayer p) {}

    /** Lang suffix of the message shown when {@link #needed} is false. */
    String refusal(ServerPlayer p) { return "nothing"; }

    private boolean needsBody() {
        return this != HERBAL_ANTIBIOTICS && this != POPPY_TEA && this != ANTIVIRAL_INJECTOR;
    }

    public final boolean canUse(ServerPlayer p) {
        TriageBody b = TriageBody.of(p);
        if (b == null && needsBody()) return p.getHealth() < p.getMaxHealth(); // no Triage: plain healing item
        return needed(p, b);
    }

    public final void apply(ServerPlayer p) {
        TriageBody b = TriageBody.of(p);
        if (b != null) {
            treat(p, b);
            b.commit();
        } else if (needsBody()) {
            p.heal(4f * tier);
        }
        treatAlways(p);
    }
}
