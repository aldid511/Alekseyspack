package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.showcase.Showcase;
import dev.aleksey.hordes.showcase.ShowcaseState;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.FlatLevelSource;

/** /hordeshowcase: the grid of every building (see {@link Showcase}). Works in flat worlds only. */
public final class ShowcaseCommand {
    private ShowcaseCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordeshowcase").requires(s -> s.hasPermission(2))
                .executes(c -> {
                    Showcase.menu(c.getSource().getServer(), m -> c.getSource().sendSuccess(() -> m, false));
                    return 1;
                })
                .then(Commands.literal("list").then(Commands.argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Showcase.CATEGORIES, b))
                        .executes(c -> {
                            Showcase.list(c.getSource().getServer(), StringArgumentType.getString(c, "part"),
                                    m -> c.getSource().sendSuccess(() -> m, false));
                            return 1;
                        })))
                .then(Commands.literal("build").executes(c -> build(c.getSource())))
                .then(named("tp", (c, p) -> {
                    var player = c.getSource().getPlayer();
                    if (player == null) return;
                    var b = p.box();
                    int ground = ShowcaseState.get(c.getSource().getServer()).corner.getY();
                    // in front of the sign, looking north at the building
                    player.teleportTo(c.getSource().getServer().overworld(), (b.minX() + b.maxX()) / 2 + 0.5, ground + 1, b.maxZ() + 2.5, 180f, 0f);
                }))
                .then(named("loot", (c, p) -> {
                    var player = c.getSource().getPlayer();
                    for (Component line : Showcase.loot(c.getSource().getServer().overworld(), p)) {
                        // a clicked sign runs the command with its output thrown away, so tell the player directly
                        if (player != null) player.sendSystemMessage(line);
                        else c.getSource().sendSuccess(() -> line, false);
                    }
                }))
                .then(Commands.literal("reroll")
                        .then(Commands.literal("all").executes(c -> refill(c.getSource(),
                                ShowcaseState.get(c.getSource().getServer()).plots)))
                        .then(name((c, p) -> refill(c.getSource(), java.util.List.of(p)))))
                .then(Commands.literal("tier").then(Commands.argument("h", IntegerArgumentType.integer(1, 5)).executes(c -> {
                    if (busy(c.getSource())) return 0; // before the week changes, or the boxes would not follow it
                    HordeState horde = HordeState.get(c.getSource().getServer());
                    int h = IntegerArgumentType.getInteger(c, "h");
                    horde.week = 1;
                    while (NightPlan.tier(horde.week) < h && horde.week < 100) horde.week++;
                    horde.setDirty();
                    return refill(c.getSource(), ShowcaseState.get(c.getSource().getServer()).plots);
                })))
                .then(Commands.literal("sleepers").then(Commands.argument("on", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"on", "off"}, b))
                        .executes(c -> {
                            if (busy(c.getSource())) return 0;
                            Showcase.sleepers(c.getSource().getServer().overworld(),
                                    StringArgumentType.getString(c, "on").equals("on"));
                            return 1;
                        })))
                .then(Commands.literal("highlight").then(Commands.argument("on", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"on", "off"}, b))
                        .executes(c -> {
                            int n = Showcase.highlight(c.getSource().getServer().overworld(),
                                    StringArgumentType.getString(c, "on").equals("on"), c.getSource().getPosition());
                            c.getSource().sendSuccess(() -> Component.literal(n + " loot boxes outlined near you. Run it again after moving."), false);
                            return 1;
                        }))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> named(
            String literal, BiConsumer<CommandContext<CommandSourceStack>, ShowcaseState.Plot> run) {
        return Commands.literal(literal).then(name(run));
    }

    /** A building by its template path, or "here" for the nearest one. */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> name(
            BiConsumer<CommandContext<CommandSourceStack>, ShowcaseState.Plot> run) {
        return Commands.argument("name", StringArgumentType.greedyString())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                        java.util.stream.Stream.concat(java.util.stream.Stream.of("here"),
                                ShowcaseState.get(c.getSource().getServer()).plots.stream().map(p -> Showcase.key(p.id()))), b))
                .executes(c -> {
                    String name = StringArgumentType.getString(c, "name");
                    var plots = ShowcaseState.get(c.getSource().getServer()).plots;
                    if (name.equals("here")) { // the building whose middle is nearest
                        var at = c.getSource().getPosition();
                        var near = plots.stream().min(java.util.Comparator.comparingDouble(p -> {
                            var m = p.box().getCenter();
                            return (m.getX() - at.x) * (m.getX() - at.x) + (m.getZ() - at.z) * (m.getZ() - at.z);
                        }));
                        if (near.isPresent()) {
                            run.accept(c, near.get());
                            return 1;
                        }
                    }
                    for (ShowcaseState.Plot p : plots) {
                        if (Showcase.key(p.id()).equals(name)) {
                            run.accept(c, p);
                            return 1;
                        }
                    }
                    c.getSource().sendFailure(Component.literal("No building called " + name + ". Try /hordeshowcase."));
                    return 0;
                });
    }

    private static boolean busy(CommandSourceStack src) {
        if (Showcase.busy()) src.sendFailure(Component.literal("Still working on the last change. Try again in a moment."));
        return Showcase.busy();
    }

    private static int refill(CommandSourceStack src, java.util.List<ShowcaseState.Plot> plots) {
        if (busy(src)) return 0;
        Showcase.refill(src.getServer().overworld(), java.util.List.copyOf(plots), src.getPosition());
        return 1;
    }

    private static int build(CommandSourceStack src) throws CommandSyntaxException {
        ServerLevel level = src.getServer().overworld();
        if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource)) {
            src.sendFailure(Component.literal("The showcase only builds in a flat world, so it can't damage a real one."));
            return 0;
        }
        ShowcaseState st = ShowcaseState.get(src.getServer());
        if (st.corner == null && !Showcase.isShowcaseWorld(src.getServer())) { // the shipped world has its own spot
            BlockPos at = BlockPos.containing(src.getPosition());
            st.corner = new BlockPos(at.getX() + 16, at.getY() - 1, at.getZ() + 16);
        }
        Showcase.build(level);
        src.sendSuccess(() -> Component.literal("Building..."), false);
        return 1;
    }
}
