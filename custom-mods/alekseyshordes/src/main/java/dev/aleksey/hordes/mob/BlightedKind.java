package dev.aleksey.hordes.mob;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;

/**
 * Every zombie kind. The regular infected (REGULAR_*) are the normal zombies of the world and the bulk of a horde
 * ({@link RegularMix}); the Blighted are the rarer elite that leads them (HordeUnits). Models and animations come from
 * tools/mob-models (mobs.js, regular.js + gen_blighted.py); attack timings here must match gen_blighted.py.
 */
public enum BlightedKind {
    /** H0 scout: leads the first hordes. Shambles, grabs and bites, or claws overhand. */
    WALKER("blighted_walker", 40, 5, 0.23, 2, 0.0, 0.0, 0.6f,
            new Attack("bite", 10, 20, 0.0f), new Attack("claw", 8, 16, 0.0f)),
    /** H1 stalker, hooded: sprints, fast double slash or a pounce. */
    RUNNER("blighted_runner", 30, 3, 0.33, 0, 0.0, 0.0, 0.45f,
            new Attack("slash", 5, 12, 0.0f), new Attack("pounce", 9, 18, 0.4f)),
    /** H3 brute: slow, tough, telegraphed hits that knock you back. */
    BRUTE("blighted_brute", 60, 12, 0.20, 6, 0.8, 1.2, 1.0f,
            new Attack("smash", 15, 28, 0.0f), new Attack("backhand", 10, 20, 0.8f)),
    /** H2 soldier: scrap plates and a pot helmet. Plain armor, slower, club or shoulder shove. */
    ARMORED("blighted_armored", 28, 5, 0.21, 8, 0.2, 0.0, 0.6f,
            new Attack("club", 12, 24, 0.0f),
            new Attack("shove", 7, 18, 0.9f)),
    /** H2 breacher: hard hat and pickaxe, plays dig while breaking blocks. */
    MINER("blighted_miner", 20, 5, 0.22, 1, 0.0, 0.0, 0.6f,
            new Attack("pick_swing", 10, 20, 0.0f),
            new Attack("pick_jab", 6, 16, 0.0f)),
    /** H2 ranged: acid sac, plays spit to lob acid, claws up close. */
    SPITTER("blighted_spitter", 16, 3, 0.23, 0, 0.0, 0.0, 0.5f,
            new Attack("claw", 8, 18, 0.0f)),
    /** H2 siege bomb: swollen and slow, plays burst for its 1.5 s fizz. */
    BLOATER("blighted_bloater", 20, 6, 0.14, 0, 0.0, 0.0, 0.7f,
            new Attack("flail", 11, 24, 0.4f)),
    /** H3 commander: plays scream to rally squads and wake den mobs. */
    SCREAMER("blighted_screamer", 30, 3, 0.26, 0, 0.0, 0.0, 0.5f,
            new Attack("claw", 6, 16, 0.0f)),
    /** H4 commander: officer coat and saber, plays rally to buff its squad. */
    CAPTAIN("blighted_captain", 80, 8, 0.24, 6, 0.5, 0.0, 0.7f,
            new Attack("saber", 9, 20, 0.0f),
            new Attack("thrust", 12, 24, 0.7f)),
    /** H5 tank: riot armor, sledgehammer and shield. Immune to knockback, hits very hard. */
    JUGGERNAUT("blighted_juggernaut", 400, 25, 0.17, 12, 1.0, 1.5, 1.1f,
            new Attack("hammer", 16, 30, 0.6f),
            new Attack("shield_bash", 10, 22, 1.4f)),
    /** H4 cavalry: a starved horse fused with its lancer (one entity). Gallops, lance thrust or rears and tramples. */
    STEED("blighted_steed", 70, 9, 0.30, 4, 0.4, 0.5, 1.2f,
            new Attack("lance", 8, 22, 1.0f),
            new Attack("trample", 12, 26, 0.8f)),
    // World walkers: natural zombie spawns, one look per biome family. Same animations as the Blighted walker but
    // duller: less health and damage, slower, long telegraphed attacks and recovery (about 2 s between swings). Animation times in
    // tools/mob-models/gen_blighted.py world_walker(); hit tick = hit seconds * 20.
    /** Desert, badlands, savanna: husk-like, does not burn. */
    PARCHED("parched_walker", 20, 3, 0.19, 0, 0.0, 0.0, 0.5f,
            new Attack("bite", 10, 20, 0.0f), new Attack("claw", 8, 16, 0.0f)),
    /** Plains, forest and everywhere else. */
    TATTERED("tattered_walker", 20, 3, 0.20, 0, 0.0, 0.0, 0.5f,
            new Attack("bite", 10, 20, 0.0f), new Attack("claw", 8, 16, 0.0f)),
    /** Snow, ice and cold taiga: a bit tougher, slowest. */
    FROSTBITTEN("frostbitten_walker", 24, 3, 0.18, 1, 0.1, 0.0, 0.5f,
            new Attack("bite", 10, 20, 0.0f), new Attack("claw", 8, 16, 0.0f)),
    /** Swamp, jungle, mangrove. */
    SODDEN("sodden_walker", 22, 3, 0.19, 0, 0.0, 0.0, 0.5f,
            new Attack("bite", 10, 20, 0.0f), new Attack("claw", 8, 16, 0.0f)),
    // Regular infected: plain people who turned. No powers.
    /** The common dead: slow, grabs and bites or claws. */
    REGULAR_WALKER("regular_walker", 20, 3, 0.20, 0, 0.0, 0.0, 0.5f,
            new Attack("bite", 10, 20, 0.0f), new Attack("claw", 8, 16, 0.0f)),
    /** Fresh and fast: slashes or pounces. Falls quickly. */
    REGULAR_RUNNER("regular_runner", 14, 2, 0.31, 0, 0.0, 0.0, 0.45f,
            new Attack("slash", 5, 12, 0.0f), new Attack("pounce", 9, 18, 0.4f)),
    /** Big and slow, hits hard. Unlike the Blighted brute it throws nothing and bullets work on it. */
    REGULAR_BRUTE("regular_brute", 50, 8, 0.19, 2, 0.6, 0.8, 0.9f,
            new Attack("smash", 15, 28, 0.0f), new Attack("backhand", 10, 20, 0.8f)),
    /** Weak, but her scream brings everything in earshot. She only makes noise: no buffs, no harm by herself. */
    REGULAR_SCREAMER("regular_screamer", 18, 2, 0.23, 0, 0.0, 0.0, 0.5f,
            new Attack("claw", 8, 18, 0.0f));

    /**
     * One attack: animation name, tick the hit lands, total ticks before the next attack, and extra
     * knockback on top of the attribute (blocks/tick, applied away from the zombie).
     */
    public record Attack(String anim, int hitTick, int length, float extraKnockback) {}

    public final String id;
    public final double health, damage, speed, armor, knockbackResistance, attackKnockback;
    /** How far past the vanilla melee box the hit still connects when it lands (dodge window). */
    public final float reachSlack;
    public final Attack[] attacks;

    BlightedKind(String id, double health, double damage, double speed, double armor, double knockbackResistance,
                 double attackKnockback, float reachSlack, Attack... attacks) {
        this.id = id;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.armor = armor;
        this.knockbackResistance = knockbackResistance;
        this.attackKnockback = attackKnockback;
        this.reachSlack = reachSlack;
        this.attacks = attacks;
    }

    /** Extra triggerable animations (not melee attacks): the behaviours for these live in the night loop. */
    public String[] extras() {
        return switch (this) {
            case MINER -> new String[]{"dig"};
            case SPITTER -> new String[]{"spit"};
            case BLOATER -> new String[]{"burst"};
            case SCREAMER, REGULAR_SCREAMER -> new String[]{"scream"};
            case CAPTAIN -> new String[]{"rally"};
            default -> new String[0];
        };
    }

    /** Brutes of both sorts, for footsteps, wind-ups and slow swings at walls. */
    public boolean brute() { return this == BRUTE || this == REGULAR_BRUTE; }

    /** The quick, light ones of both sorts. */
    public boolean quick() { return this == RUNNER || this == SCREAMER || this == REGULAR_RUNNER || this == REGULAR_SCREAMER; }

    /** True for everything that is not Blighted: the regular infected and the older biome walkers. They grow with the weeks when they spawn. */
    public boolean world() {
        return ordinal() >= PARCHED.ordinal();
    }

    public AttributeSupplier.Builder attributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResistance)
                .add(Attributes.ATTACK_KNOCKBACK, attackKnockback)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
    }
}
