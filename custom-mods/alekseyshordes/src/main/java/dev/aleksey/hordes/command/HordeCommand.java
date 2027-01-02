package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * /horde status | week <n> | cap [n] | warn | night start | night end | clear | far | raid | squad <week> | walkers [herd <size> | noise] | loot ... (LootCommand) | story ... (StoryCommand) | hitblock | fixturret | testplayer | enable | disable. Op level 2, for tests.
 * /horde cap n sets how many horde mobs may be alive at once (per base) and saves it to the config.
 * /horde week n sets the week of the NEXT night (next evening); weeks 1 and 2 have none. /horde night start begins the night right now.
 */
public final class HordeCommand {

    /** One full swing of an item by the test player, aimed at the target's head, torso, arm or leg. */
    private static int testHit(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, String part)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var fake = dev.aleksey.hordes.swarm.Swarm.testPlayer;
        if (fake == null || !(net.minecraft.commands.arguments.EntityArgument.getEntity(c, "target") instanceof net.minecraft.world.entity.LivingEntity t)) return 0;
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "item"));
        var stack = new net.minecraft.world.item.ItemStack(item);
        fake.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        double dx = t.getX() - fake.getX(), dz = t.getZ() - fake.getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        double side = part.equals("arm") ? t.getBbWidth() * 0.65 : 0;
        double height = switch (part) {
            case "torso", "arm" -> t.getBbHeight() * 0.55;
            case "leg" -> t.getBbHeight() * 0.2;
            default -> t.getEyeHeight();
        };
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz) + Math.atan2(side, flat));
        fake.setYRot(yaw);
        fake.setYHeadRot(yaw);
        fake.setXRot((float) Math.toDegrees(Math.atan2(fake.getEyeY() - (t.getY() + height), Math.max(0.1, flat - t.getBbWidth() / 2))));
        float before = t.getHealth();
        t.hurt(t.damageSources().playerAttack(fake), dev.aleksey.hordes.melee.Melee.itemDamage(stack));
        float after = Math.max(0, t.getHealth());
        c.getSource().sendSuccess(() -> Component.literal("Hit " + before + " -> " + after), false);
        return 1;
    }

    private HordeCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("horde").requires(s -> s.hasPermission(2))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(dev.aleksey.hordes.loot.LootCommand.tree())
                .then(dev.aleksey.hordes.story.StoryCommand.tree())
                .then(Commands.literal("week").then(Commands.argument("n", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                    CommandSourceStack s = c.getSource();
                    HordeState st = HordeState.get(s.getServer());
                    st.week = IntegerArgumentType.getInteger(c, "n");
                    long dt = s.getLevel().getDayTime();
                    long day = dt / 24000L;
                    long next = (dt % 24000L) < HordeDirector.NIGHT_TOD ? day : day + 1;
                    // Weeks 1 and 2 have no night: this is their first day, and the horde comes in week 3.
                    st.nightDay = NightPlan.isQuiet(st.week) ? day + (NightPlan.FIRST_WEEK - st.week + 1) * HordeState.DAYS_PER_WEEK - 1 : next;
                    st.warnedFor = -1;
                    st.touch();
                    s.sendSuccess(() -> Component.literal("Week " + st.week + ". Next horde night: day " + (st.nightDay + 1) + "."), true);
                    return st.week;
                })))
                .then(Commands.literal("cap")
                        .executes(c -> {
                            c.getSource().sendSuccess(() -> Component.literal("Live cap: " + DirectorConfig.liveCap() + " horde mobs per base."), false);
                            return DirectorConfig.liveCap();
                        })
                        .then(Commands.argument("n", IntegerArgumentType.integer(10, 1000)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "n");
                            DirectorConfig.setLiveCap(n);
                            c.getSource().sendSuccess(() -> Component.literal("Live cap set to " + n + " horde mobs per base."), true);
                            return n;
                        })))
                .then(Commands.literal("warn").executes(c -> {
                    HordeDirector.warn(c.getSource().getServer(), HordeState.get(c.getSource().getServer()));
                    return 1;
                }))
                .then(Commands.literal("night")
                        .then(Commands.literal("start").executes(c -> {
                            ServerLevel l = c.getSource().getServer().overworld();
                            HordeState st = HordeState.get(l.getServer());
                            if (st.night) { c.getSource().sendFailure(Component.literal("A night is already running.")); return 0; }
                            // Forced start: make "today" the night day and push the clock to dusk, or the tick would end it at once.
                            long dt = l.getDayTime();
                            long day = dt / 24000L;
                            long tod = dt % 24000L;
                            st.nightDay = day;
                            st.week = Math.max(st.week, NightPlan.FIRST_WEEK); // in the quiet weeks this is the first night, early
                            if (tod < HordeDirector.NIGHT_TOD || tod >= 23000L) l.setDayTime(day * 24000L + HordeDirector.NIGHT_TOD);
                            HordeDirector.startNight(l, st);
                            return 1;
                        }))
                        .then(Commands.literal("end").executes(c -> {
                            ServerLevel l = c.getSource().getServer().overworld();
                            HordeState st = HordeState.get(l.getServer());
                            if (!st.night) { c.getSource().sendFailure(Component.literal("No night is running.")); return 0; }
                            HordeDirector.endNight(l, st);
                            return 1;
                        })))
                .then(Commands.literal("far").executes(c -> {
                    var far = HordeDirector.farMobs(c.getSource().getServer().overworld());
                    c.getSource().sendSuccess(() -> Component.literal(far.size() + " horde mobs far from their target\n"
                            + String.join("\n", far.subList(0, Math.min(15, far.size())))), false);
                    return far.size();
                }))
                .then(Commands.literal("clear").executes(c -> {
                    int n = HordeDirector.clear(c.getSource().getServer().overworld());
                    c.getSource().sendSuccess(() -> Component.literal("Removed " + n + " horde mobs."), true);
                    return n;
                }))
                .then(Commands.literal("revive").then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player()).executes(c -> {
                    net.minecraft.server.level.ServerPlayer p = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player");
                    p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    dev.aleksey.hordes.defense.DefenseRegistry.get(c.getSource().getServer()).clearLoss(p.getUUID());
                    dev.aleksey.survival.body.Body.of(p).reset();
                    p.setHealth(p.getMaxHealth());
                    p.getFoodData().setFoodLevel(20);
                    c.getSource().sendSuccess(() -> Component.literal("Revived " + p.getName().getString() + "."), true);
                    return 1;
                })))
                .then(Commands.literal("squad").then(Commands.argument("week", IntegerArgumentType.integer(1, 1000))
                        .executes(c -> squad(c, null))
                        .then(Commands.literal("regular").executes(c -> squad(c, false)))
                        .then(Commands.literal("blighted").executes(c -> squad(c, true)))))
                .then(Commands.literal("power")
                        .then(Commands.literal("status").executes(c -> {
                            String all = dev.aleksey.hordes.mob.BlightedPowers.FIRED.toString();
                            c.getSource().sendSuccess(() -> Component.literal("Powers landed: " + all), false);
                            return 1;
                        }))
                        .then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(POWER_KINDS, b))
                                .executes(HordeCommand::power)))
                .then(Commands.literal("walkers").executes(c -> {
                            var t = dev.aleksey.hordes.mob.WorldSpawner.today(c.getSource().getServer().overworld());
                            var here = dev.aleksey.hordes.mob.Districts.around(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                            int crowd = dev.aleksey.hordes.mob.WorldSpawner.capAt(c.getSource().getLevel(), t, here);
                            c.getSource().sendSuccess(() -> Component.literal("Zombies above ground: week " + t.week() + ", "
                                    + Math.round(100 * t.progress()) + "% of the way to the horde night, " + (t.night() ? "night" : "day") + ". Up to " + t.cap()
                                    + " around each player; " + (t.herdMinutes() == 0 ? "no herds yet." : "a herd of " + t.herdSize() + " about every " + t.herdMinutes() + " minutes.")
                                    + " Here (" + here.label + "): up to " + crowd + "."), false);
                            return t.cap();
                        })
                        .then(Commands.literal("herd").then(Commands.argument("size", IntegerArgumentType.integer(1, 60)).executes(c -> {
                            int n = dev.aleksey.hordes.mob.WorldSpawner.herd(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()),
                                    IntegerArgumentType.getInteger(c, "size"), null);
                            c.getSource().sendSuccess(() -> Component.literal("Spawned a herd of " + n + "."), true);
                            return n;
                        })))
                        .then(Commands.literal("orders").executes(c -> {
                            var all = dev.aleksey.hordes.mob.Lure.describe(c.getSource().getLevel());
                            c.getSource().sendSuccess(() -> Component.literal(all.size() + " zombies on their way somewhere\n"
                                    + String.join("\n", all.subList(0, Math.min(15, all.size())))), false);
                            return all.size();
                        }))
                        .then(Commands.literal("noise").executes(c -> {
                            int n = dev.aleksey.hordes.mob.Lure.noise(c.getSource().getLevel(), c.getSource().getPosition(),
                                    dev.aleksey.hordes.WorldConfig.GUN_NOISE.get());
                            c.getSource().sendSuccess(() -> Component.literal(n + " zombies heard that."), true);
                            return n;
                        })))
                .then(Commands.literal("testplayer")
                        .then(Commands.literal("off").executes(c -> {
                            dev.aleksey.hordes.swarm.Swarm.testPlayer = null;
                            return 1;
                        }))
                        .then(Commands.literal("move").then(Commands.argument("to", BlockPosArgument.blockPos()).executes(c -> {
                            var fake = dev.aleksey.hordes.swarm.Swarm.testPlayer;
                            if (fake == null) return 0;
                            fake.setPos(BlockPosArgument.getLoadedBlockPos(c, "to").getBottomCenter());
                            return 1;
                        })))
                        .then(Commands.literal("sneak").then(Commands.argument("on", com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c -> {
                            var fake = dev.aleksey.hordes.swarm.Swarm.testPlayer;
                            if (fake == null) return 0;
                            fake.setShiftKeyDown(com.mojang.brigadier.arguments.BoolArgumentType.getBool(c, "on"));
                            return 1;
                        })))
                        .then(Commands.literal("down").then(Commands.argument("on", com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c -> {
                            var fake = dev.aleksey.hordes.swarm.Swarm.testPlayer;
                            if (fake == null) return 0;
                            var body = dev.aleksey.survival.body.Body.of(fake);
                            if (com.mojang.brigadier.arguments.BoolArgumentType.getBool(c, "on")) dev.aleksey.survival.body.Down.knockDown(fake, body);
                            else dev.aleksey.survival.body.Down.standUp(fake, body, fake.getMaxHealth());
                            return 1;
                        })))
                        .then(Commands.literal("noticed").then(Commands.argument("by", net.minecraft.commands.arguments.EntityArgument.entity()).executes(c -> {
                            // would this mob, as it stands, notice the test player?
                            var fake = dev.aleksey.hordes.swarm.Swarm.testPlayer;
                            boolean yes = fake != null && net.minecraft.commands.arguments.EntityArgument.getEntity(c, "by") instanceof net.minecraft.world.entity.Mob m
                                    && dev.aleksey.hordes.swarm.Senses.notices(m, fake);
                            c.getSource().sendSuccess(() -> Component.literal(yes ? "Noticed." : "Not noticed."), false);
                            return yes ? 1 : 0;
                        })))
                        .then(Commands.literal("hit").then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.entity())
                                .then(Commands.argument("item", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                        .executes(c -> testHit(c, "head"))
                                        .then(Commands.argument("part", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .executes(c -> testHit(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "part")))))))
                        .then(Commands.literal("stats").executes(c -> {
                            String stats = dev.aleksey.hordes.swarm.TargetChoice.takeStats();
                            c.getSource().sendSuccess(() -> Component.literal(stats), false);
                            return 1;
                        }))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("home", BlockPosArgument.blockPos()).executes(c -> {
                                    // A pretend survival player and their Home Block, for load tests on an empty server.
                                    ServerLevel l = c.getSource().getLevel();
                                    var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
                                    BlockPos p = BlockPosArgument.getLoadedBlockPos(c, "pos");
                                    fake.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                                    fake.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                                    dev.aleksey.hordes.defense.DefenseRegistry.get(l.getServer()).add(l,
                                            BlockPosArgument.getLoadedBlockPos(c, "home"), fake.getUUID(),
                                            dev.aleksey.hordes.defense.DefenseKind.HOME);
                                    dev.aleksey.hordes.swarm.Swarm.testPlayer = fake;
                                    c.getSource().sendSuccess(() -> Component.literal("Test player placed."), false);
                                    return 1;
                                }))))
                .then(Commands.literal("hitblock").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("damage", IntegerArgumentType.integer(1)).executes(c -> {
                            boolean broke = dev.aleksey.hordes.breach.BlockDamage.hit(c.getSource().getLevel(),
                                    BlockPosArgument.getLoadedBlockPos(c, "pos"), IntegerArgumentType.getInteger(c, "damage"));
                            c.getSource().sendSuccess(() -> Component.literal(broke ? "Broken." : "Still standing."), false);
                            return broke ? 1 : 0;
                        }))))
                .then(Commands.literal("fixturret").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
                    boolean ok = dev.aleksey.hordes.defense.TurretWreck.restore(c.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(c, "pos"));
                    if (!ok) c.getSource().sendFailure(Component.literal("There is no wrecked turret there."));
                    return ok ? 1 : 0;
                })))
                .then(Commands.literal("raid").executes(c -> {
                    net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
                    ServerLevel l = c.getSource().getServer().overworld();
                    var home = HordeDirector.homes(l).get(p.getUUID());
                    if (home == null) { c.getSource().sendFailure(Component.literal("Place your Home Block first.")); return 0; }
                    var den = dev.aleksey.hordes.den.DenSites.nearestUncleared(l, home);
                    if (den == null) { c.getSource().sendFailure(Component.literal("No uncleared den near your base.")); return 0; }
                    int n = dev.aleksey.hordes.den.DenRaids.send(l, HordeState.get(l.getServer()), p.getUUID(), home, den, 0.5, p);
                    if (n == 0) c.getSource().sendFailure(Component.literal("No room for a raid on that side of your base."));
                    return n;
                }))
                .then(Commands.literal("enable").executes(c -> setEnabled(c.getSource(), true)))
                .then(Commands.literal("disable").executes(c -> setEnabled(c.getSource(), false))));
    }

    private static int setEnabled(CommandSourceStack s, boolean on) {
        HordeState st = HordeState.get(s.getServer());
        st.enabled = on;
        st.touch();
        s.sendSuccess(() -> Component.literal("Horde director " + (on ? "enabled." : "disabled.")), true);
        return 1;
    }

    private static int status(CommandSourceStack s) {
        ServerLevel l = s.getServer().overworld();
        HordeState st = HordeState.get(s.getServer());
        long dt = l.getDayTime();
        String theme = NightPlan.theme(st.week, l.getSeed());
        s.sendSuccess(() -> Component.literal("Horde director " + (st.enabled ? "on" : "off") + ". Week " + st.week + " \"" + theme
                + "\" (tier H" + NightPlan.tier(st.week) + (NightPlan.isEndless(st.week) ? ", endless" : "") + ", "
                + NightPlan.count(st.week) + " mobs per base). Today is day " + (dt / 24000L + 1) + ", night on day " + (st.nightDay + 1)
                + ". Night running: " + st.night + ", live " + HordeDirector.liveCount(l) + " (cap " + DirectorConfig.liveCap() + " per base)" + ", queued " + HordeDirector.queued(st) + "."), false);
        return 1;
    }

    private static final java.util.List<String> POWER_KINDS = java.util.List.of("walker", "runner", "armored", "miner", "spitter",
            "bloater", "brute", "screamer", "captain", "steed", "juggernaut");

    /** One Blighted of the kind with three regulars, 8 blocks behind the caller (or north of the test player). */
    private static int power(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c) {
        String kind = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "kind");
        if (!POWER_KINDS.contains(kind)) {
            c.getSource().sendFailure(Component.literal("Kinds: " + String.join(", ", POWER_KINDS)));
            return 0;
        }
        var level = c.getSource().getLevel();
        @SuppressWarnings("unchecked")
        var type = (net.minecraft.world.entity.EntityType<dev.aleksey.hordes.mob.BlightedZombie>) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .get(dev.aleksey.hordes.AlekseysHordes.id("blighted_" + kind));
        net.minecraft.world.entity.LivingEntity victim = c.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity e
                ? e : dev.aleksey.hordes.swarm.Swarm.testPlayer;
        BlockPos at = BlockPos.containing(c.getSource().getPosition());
        if (victim != null) {
            var back = net.minecraft.world.phys.Vec3.directionFromRotation(0, victim.getYRot()).scale(-8);
            at = BlockPos.containing(victim.position().add(back));
        }
        if (!HordeDirector.testPower(level, type, at, victim)) return 0;
        c.getSource().sendSuccess(() -> Component.literal("Spawned a blighted " + kind + " with three regulars."), true);
        return 1;
    }

    private static int squad(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c, Boolean blighted) {
        int n = HordeDirector.testSquad(c.getSource().getLevel(), IntegerArgumentType.getInteger(c, "week"),
                BlockPos.containing(c.getSource().getPosition()), 10, blighted);
        c.getSource().sendSuccess(() -> Component.literal("Spawned " + n + " mobs of that week."), true);
        return n;
    }
}
