package dev.aleksey.hordes.story;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * /horde story reset | opening | scouts | nomad | taunt | day21 | hardcore on|off | clue | status. For tests: each jumps
 * to a moment of the story, and the game then plays it by its own rules. The clock only ever moves forward.
 */
public final class StoryCommand {
    /** Owner of a party sent from the console, where there is no player. */
    static final UUID NOBODY = new UUID(0L, 2L);
    private static final int EVENING = 12600;

    private StoryCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("story")
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    forget(p);
                    return say(c.getSource(), () -> "Your story starts over: the next Home Block you place in survival is the first one.");
                }))
                .then(Commands.literal("opening").executes(c -> send(c.getSource(), true)))
                .then(Commands.literal("scouts").executes(c -> send(c.getSource(), false)))
                .then(Commands.literal("nomad").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    forget(p);
                    jump(c.getSource(), 7, EVENING);
                    return say(c.getSource(), () -> Hardcore.sheltered(p) ? "It is the evening of day 14. The Nomad call only comes without a Home Block: pick yours up."
                            : "It is the evening of day 14. Get under a roof and stand still.");
                }))
                .then(Commands.literal("taunt").executes(c -> {
                    forget(c.getSource().getPlayerOrException());
                    jump(c.getSource(), 1, EVENING);
                    return say(c.getSource(), () -> "It is the evening before the first horde night. Get under a roof and stand still.");
                }))
                .then(Commands.literal("day21").executes(c -> {
                    jump(c.getSource(), 0, HordeDirector.NIGHT_TOD - 200);
                    return say(c.getSource(), () -> "The first horde night starts in 10 seconds. From then on, a death without a Home Block is final.");
                }))
                .then(Commands.literal("hardcore")
                        .then(Commands.literal("on").executes(c -> hardcore(c.getSource(), true)))
                        .then(Commands.literal("off").executes(c -> hardcore(c.getSource(), false))))
                .then(Commands.literal("clue").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.getInventory().placeItemBackInInventory(Clues.first(p.serverLevel(), p.blockPosition()));
                    return 1;
                }))
                .then(Commands.literal("status").executes(c -> status(c.getSource())));
    }

    private static int say(CommandSourceStack s, Supplier<String> text) {
        s.sendSuccess(() -> Component.literal(text.get()), true);
        return 1;
    }

    private static void forget(ServerPlayer p) {
        StoryState story = StoryState.get(p.server);
        story.opened.remove(p.getUUID());
        story.nomad.remove(p.getUUID());
        story.taunted.remove(p.getUUID());
        story.setDirty();
    }

    /** Makes it this time of day with the first horde night so many days away: today, or tomorrow if that hour is past. */
    private static void jump(CommandSourceStack s, int daysLeft, int timeOfDay) {
        ServerLevel level = s.getServer().overworld();
        HordeState st = HordeState.get(s.getServer());
        if (st.night) HordeDirector.endNight(level, st);
        HordeDirector.clear(level);
        long now = level.getDayTime(), day = now / 24000L + (now % 24000L > timeOfDay ? 1 : 0);
        level.setDayTime(day * 24000L + timeOfDay);
        st.enabled = true;
        st.story = true;
        st.hardcore = false;
        st.nightDay = day + daysLeft;
        st.week = Math.max(1, NightPlan.FIRST_WEEK - daysLeft / (int) HordeState.DAYS_PER_WEEK);
        st.warnedFor = -1;
        st.touch();
    }

    /** At your own Home Block, or around you if you have none. */
    private static int send(CommandSourceStack s, boolean first) {
        ServerPlayer p = s.getPlayer();
        ServerLevel level = s.getServer().overworld();
        BlockPos at = BlockPos.containing(s.getPosition());
        UUID owner = p == null ? NOBODY : p.getUUID();
        for (DefenseRegistry.Entry e : DefenseRegistry.get(s.getServer()).ownedBy(owner)) if (e.kind() == DefenseKind.HOME) at = e.pos();
        if (first && p != null) {
            StoryState.get(s.getServer()).opened.add(owner);
        }
        Opening.start(level, owner, at, first);
        return say(s, () -> first ? "The opening plays." : "A scouting party is on its way.");
    }

    private static int hardcore(CommandSourceStack s, boolean on) {
        HordeState st = HordeState.get(s.getServer());
        st.hardcore = on;
        st.touch();
        return say(s, () -> on ? "A death without a Home Block is final now." : "Deaths are not final.");
    }

    private static int status(CommandSourceStack s) throws CommandSyntaxException {
        HordeState st = HordeState.get(s.getServer());
        StoryState story = StoryState.get(s.getServer());
        ServerPlayer p = s.getPlayer();
        String you = p == null ? "" : " You: opening " + (story.opened.contains(p.getUUID()) ? "done" : "to come") + ", Nomad call "
                + (story.nomad.contains(p.getUUID()) ? "done" : "not heard") + ", taunt " + (story.taunted.contains(p.getUUID()) ? "done" : "not heard")
                + ", next death " + (Hardcore.deathIsFinal(p) ? "FINAL" : "not final") + ".";
        return say(s, () -> "Week " + st.week + ", first calls " + (st.story ? "on" : "off (world from before the day 21 calendar)")
                + ", death without a Home Block " + (st.hardcore ? "final" : "not final yet") + ", " + story.parties.size() + " scouting parties under way." + you);
    }
}
