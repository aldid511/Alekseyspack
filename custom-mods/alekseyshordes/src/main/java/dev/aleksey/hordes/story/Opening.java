package dev.aleksey.hordes.story;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.den.DenSites;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.Iterator;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The opening: a player's first Home Block brings a scream from downtown, the red text and a scouting party whose scout
 * drops the first clue. It happens once; moving the block does not repeat it. Every refractory placed brings a scouting
 * party too, without the scream. Creative players are left alone; /horde story plays all of it.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Opening {
    /** On every member of a party, with the owner's id behind it. */
    private static final String PARTY = "ah_party:";
    /** On the scout that carries the first clue. */
    private static final String CLUE = "ah_clue_1";

    /** Seconds from the scream to the red text, and from there to the party. */
    private static final int TEXT_AFTER = 4, PARTY_AFTER = 5;
    /** Zombies in a party at H0, the scout included; each tier adds one. The first party is 0 to 2 bigger. */
    private static final int SIZE = 7;
    /** A party that finds no ground to appear on is given up after this many seconds. */
    private static final int GIVE_UP = 180;
    /** The first party can't take the Home Block below this share of its health, while it lives and at most a day. */
    private static final double SAFE_SHARE = 0.25;
    private static final int FIGHT_TICKS = 24000;

    enum Step { SCREAM, TEXT, PARTY, FIGHT }

    private Opening() {}

    /** Whether this player's opening is still to come. */
    static boolean pending(ServerPlayer player) {
        return !StoryState.get(player.server).opened.contains(player.getUUID()) && !Hardcore.sheltered(player);
    }

    public static void onPlaced(ServerLevel level, ServerPlayer owner, DefenseKind kind, BlockPos pos) {
        StoryState story = StoryState.get(level.getServer());
        if (owner.isCreative() || level.dimension() != Level.OVERWORLD) return;
        if (!kind.isHome()) start(level, owner.getUUID(), pos, false);
        else if (story.opened.add(owner.getUUID())) {
            story.setDirty();
            start(level, owner.getUUID(), pos, true);
        }
    }

    /** Plays it now for a base at this spot: the whole opening, or only a scouting party. */
    static void start(ServerLevel level, UUID owner, BlockPos home, boolean first) {
        StoryState story = StoryState.get(level.getServer());
        story.parties.add(new StoryState.Party(owner, home.immutable(), first, epicenter(level, home), first ? Step.SCREAM : Step.TEXT, level.getGameTime()));
        story.setDirty();
    }

    /** Direction of the nearest standing tower (radians from east to south), or a random one. */
    static double epicenter(ServerLevel level, BlockPos from) {
        ChunkPos den = DenSites.nearestUncleared(level, from);
        return den == null ? level.getRandom().nextDouble() * Math.PI * 2 : Math.atan2(den.getMiddleBlockZ() - from.getZ(), den.getMiddleBlockX() - from.getX());
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 7) return;
        StoryState story = StoryState.get(level.getServer());
        for (Iterator<StoryState.Party> it = story.parties.iterator(); it.hasNext();) {
            StoryState.Party p = it.next();
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(p.owner);
            if (owner == null && !p.owner.equals(StoryCommand.NOBODY)) continue; // it waits for them
            if (advance(level, p, owner)) it.remove();
            story.setDirty();
        }
    }

    /** One second of a party. True when it is over. */
    private static boolean advance(ServerLevel level, StoryState.Party p, @Nullable ServerPlayer owner) {
        long now = level.getGameTime(), seconds = (now - p.since) / 20;
        switch (p.step) {
            case SCREAM -> {
                if (owner != null) StoryPayload.send(owner, StoryPayload.SCREAM, p.angle);
                next(p, Step.TEXT, now);
            }
            case TEXT -> {
                if (p.first && seconds < TEXT_AFTER) return false;
                if (owner != null) RedText.show(owner, "message.alekseyshordes.something_is_coming");
                next(p, Step.PARTY, now);
            }
            case PARTY -> {
                if (seconds < PARTY_AFTER) return false;
                HordeState st = HordeState.get(level.getServer());
                int size = SIZE + NightPlan.tier(st.week) + (p.first ? level.getRandom().nextInt(3) - 1 : 0);
                int n = HordeDirector.spawnScouts(level, st, p.owner, p.home, p.angle, size, PARTY + p.owner);
                if (n == 0 && seconds < GIVE_UP) return false;
                if (n == 0) {
                    // No room anywhere: the first clue must not be lost with the scout.
                    if (p.first) drop(level, p.home.above());
                    return true;
                }
                if (!p.first) return true;
                for (BlightedZombie z : party(level, p.owner)) if (z.getTags().contains(HordeDirector.SCOUT)) z.addTag(CLUE);
                next(p, Step.FIGHT, now);
            }
            case FIGHT -> {
                return now - p.since > FIGHT_TICKS || party(level, p.owner).isEmpty();
            }
        }
        return false;
    }

    private static void next(StoryState.Party p, Step step, long now) {
        p.step = step;
        p.since = now;
    }

    private static java.util.List<? extends BlightedZombie> party(ServerLevel level, UUID owner) {
        return level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), z -> z.isAlive() && z.getTags().contains(PARTY + owner));
    }

    /** What is left of a hit on a Home Block: the first scouting party can hurt it, but not end the game. */
    public static int limitDamage(MinecraftServer server, @Nullable UUID owner, int health, int amount) {
        if (owner == null) return amount;
        for (StoryState.Party p : StoryState.get(server).parties) {
            if (p.first && p.step == Step.FIGHT && p.owner.equals(owner)) {
                return Math.min(amount, Math.max(0, health - (int) (DefenseKind.HOME.maxHealth() * SAFE_SHARE)));
            }
        }
        return amount;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof BlightedZombie z && z.level() instanceof ServerLevel level && z.removeTag(CLUE)) drop(level, z.blockPosition());
    }

    private static void drop(ServerLevel level, BlockPos at) {
        ItemEntity item = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, Clues.first(level, at));
        item.setUnlimitedLifetime();
        item.setInvulnerable(true);
        item.setGlowingTag(true);
        level.addFreshEntity(item);
    }
}
