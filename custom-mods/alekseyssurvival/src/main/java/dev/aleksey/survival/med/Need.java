package dev.aleksey.survival.med;

import static dev.aleksey.survival.med.Med.*;

import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import java.util.List;

/** What can be wrong, worst first, and which medicines treat it, the one to take first in front. */
public enum Need {
    HEAVY_BLEED(true, STERILE_GAUZE, HEMOSTATIC_DRESSING, MEDKIT, TOURNIQUET, COMBAT_STIM),
    LIGHT_BLEED(true, BANDAGE, HERBAL_SALVE, WOUND_GEL, STERILE_GAUZE, MEDKIT, HEMOSTATIC_DRESSING, COMBAT_STIM),
    LOST(true, SURGICAL_KIT),
    BROKEN(true, SPLINT, PLASTER_CAST, BONE_KNIT_SERUM),
    BURN(true, WOUND_GEL, ANTISEPTIC, HERBAL_SALVE, MEDKIT, COMBAT_STIM),
    HURT(true, HERBAL_SALVE, WOUND_GEL, BANDAGE, MEDKIT, STERILE_GAUZE, HEMOSTATIC_DRESSING, COMBAT_STIM, ANTISEPTIC),
    INFECTION(false, HERBAL_ANTIBIOTICS, ANTIBIOTICS, ANTIVIRAL_INJECTOR, ANTISEPTIC),
    CONCUSSION(false, PAINKILLERS, POPPY_TEA, MORPHINE, COMBAT_STIM),
    PAIN(false, PAINKILLERS, POPPY_TEA, MORPHINE, COMBAT_STIM),
    STRESS(false, POPPY_TEA, CALMING_DROPS);

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    /** Belongs to a part, not to the whole body. */
    public final boolean ofPart;
    public final List<Med> meds;

    Need(boolean ofPart, Med... meds) {
        this.ofPart = ofPart;
        this.meds = List.of(meds);
    }

    /** From what the client knows too: health in percent (0 = lost), bleed level, broken, burned. */
    public boolean on(int health, int bleed, boolean broken, boolean burned) {
        return switch (this) {
            case HEAVY_BLEED -> bleed == Body.HEAVY;
            case LIGHT_BLEED -> bleed == Body.LIGHT;
            case LOST -> health == 0;
            case BROKEN -> broken;
            case BURN -> burned;
            case HURT -> health > 0 && health < 95;
            default -> false;
        };
    }

    boolean on(Body b, BodyPart p) {
        var s = b.part(p);
        return on(s.lost() ? 0 : Math.max(1, Math.round(100 * s.health() / p.max())), s.bleed(), s.broken(), s.burned());
    }

    /** Worth a medicine from the panic button: scratches, a little infection and stress wait for the body tab. */
    boolean urgent(Body b) {
        return switch (this) {
            case HURT -> java.util.Arrays.stream(BodyPart.values()).anyMatch(p -> !b.lost(p) && b.part(p).health() < p.max() * 0.7f);
            case INFECTION -> b.infection >= 25;
            case CONCUSSION -> b.concussion > 100;
            case PAIN -> b.painFelt() >= 30;
            case STRESS -> b.stress >= 75;
            default -> java.util.Arrays.stream(BodyPart.values()).anyMatch(p -> on(b, p));
        };
    }
}
