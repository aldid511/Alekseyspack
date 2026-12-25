package dev.aleksey.hordes.client.scene;

import dev.aleksey.hordes.client.hotzone.HotZoneFx;
import java.util.List;
import java.util.Locale;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * The boss's scenes: what he says, which face he wears and in which colour. Lines and rules are in the Game vision
 * doc ("The voice", "The ending", "How the boss scenes play"). Name and description are the command list.
 */
enum Scene {
    NOMAD("The Nomad's first call, green, name still hidden", Face.CALM, false, false, false,
            "Oh, Nomad...",
            "I have watched you crawl from house to house, eating what the dead left behind.",
            "No walls. No fire. No Home Block to protect you.",
            "I heard you holding your breath behind that door. Every night I come a little closer.",
            "Your mind will soon be mine."),
    TAUNT("The taunt before the first horde night, red", Face.RED, true, false, false,
            "Such pretty walls. You must be proud.",
            "Finish them. Take your time. I want them to be your best work.",
            "My children have never seen a home before.",
            "Tomorrow, they will want to come inside."),
    STILLRUNNING("The taunt if you still have no Home Block, red", Face.RED, true, false, false,
            "Still running, Nomad?",
            "I gave you weeks. I gave you warnings. You gave me nothing to break.",
            "Then I will break you instead.",
            "Run. It is so much better when you run."),
    ATTACKED("How the box looks while you are being attacked: small, top left", Face.NAMED, false, false, false,
            "Every night I come a little closer. Can you feel me?",
            "No walls. No fire. No Home Block to protect you.",
            "Your mind will soon be mine."),
    LASTWORDS("His last words as he falls, with his name", Face.NAMED, false, true, false,
            "You think you have killed a god?",
            "I am the least of them. I only held the door.",
            "And now they know your name, Nomad."),
    PARTING("\"A parting gift...\": see-through, doubled and fading", Face.LAUGH, true, true, true,
            "A parting gift...");

    enum Face {
        CALM("calm"), RED("red"), NAMED("name"), LAUGH("laugh");

        final String file;
        Face(String file) { this.file = file; }
    }

    final String description;
    final Face face;
    final boolean red, named, fading;
    final List<String> lines;

    Scene(String description, Face face, boolean red, boolean named, boolean fading, String... lines) {
        this.description = description;
        this.face = face;
        this.red = red;
        this.named = named;
        this.fading = fading;
        this.lines = List.of(lines);
    }

    String command() { return name().toLowerCase(Locale.ROOT); }

    /** Heard at home, at night: he groans between the lines, and each groan comes with a flash. */
    boolean isCall() { return this == NOMAD || this == TAUNT || this == STILLRUNNING; }

    SoundEvent sound() {
        if (this == PARTING) return SoundEvents.WITCH_CELEBRATE;
        return red ? SoundEvents.ELDER_GUARDIAN_CURSE : SoundEvents.WARDEN_AGITATED;
    }

    HotZoneFx.Ripple ripple() {
        if (fading) return HotZoneFx.Ripple.SHIFTING;
        return red ? HotZoneFx.Ripple.RED : HotZoneFx.Ripple.VIRUS;
    }
}
