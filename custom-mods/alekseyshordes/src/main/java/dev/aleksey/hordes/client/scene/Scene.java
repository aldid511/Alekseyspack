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
    NOMAD("The Nomad's first call, green, name still hidden", "nnnnl", false, false, false,
            "Oh, Nomad...",
            "I have watched you crawl from house to house, eating what the dead left behind.",
            "No walls. No fire. No Home Block to protect you.",
            "I heard you holding your breath behind that door. Every night I come a little closer.",
            "Your mind will soon be mine."),
    TAUNT("The taunt before the first horde night, red", "nnll", true, false, false,
            "Such pretty walls. You must be proud.",
            "Finish them. Take your time. I want them to be your best work.",
            "My children have never seen a home before.",
            "Tomorrow, they will want to come inside."),
    STILLRUNNING("The taunt if you still have no Home Block, red", "nnnl", true, false, false,
            "Still running, Nomad?",
            "I gave you weeks. I gave you warnings. You gave me nothing to break.",
            "Then I will break you instead.",
            "Run. It is so much better when you run."),
    ATTACKED("How the box looks while you are being attacked: small, top left", "nnn", false, false, false,
            "Every night I come a little closer. Can you feel me?",
            "No walls. No fire. No Home Block to protect you.",
            "Your mind will soon be mine."),
    LASTWORDS("His last words as he falls, with his name", "ddd", false, true, false,
            "You think you have killed a god?",
            "I am the least of them. I only held the door.",
            "And now they know your name, Nomad."),
    PARTING("\"A parting gift...\": see-through, doubled and fading", "l", true, true, true,
            "A parting gift...");

    /** The pictures in textures/gui/scene (tools/scene-art/faces.py). Only the calm one has a second, talking frame. */
    enum Face {
        NEUTRAL("face_neutral", "face_speaking"), LAUGHING("face_laughing", "face_laughing"), DYING("face_dying", "face_dying");

        final String shut, open;
        Face(String shut, String open) {
            this.shut = shut;
            this.open = open;
        }
    }

    final String description;
    /** One letter per line: n neutral, l laughing, d dying. */
    private final String faces;
    final boolean red, named, fading;
    final List<String> lines;

    Scene(String description, String faces, boolean red, boolean named, boolean fading, String... lines) {
        this.description = description;
        this.faces = faces;
        this.red = red;
        this.named = named;
        this.fading = fading;
        this.lines = List.of(lines);
    }

    Face face(int line) {
        return switch (faces.charAt(line)) {
            case 'l' -> Face.LAUGHING;
            case 'd' -> Face.DYING;
            default -> Face.NEUTRAL;
        };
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
