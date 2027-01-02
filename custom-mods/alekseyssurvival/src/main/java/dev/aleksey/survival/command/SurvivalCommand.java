package dev.aleksey.survival.command;

import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.gear.Wear;
import dev.aleksey.survival.gear.Gear;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.bars.PassOut;
import dev.aleksey.survival.bars.Stress;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.body.Down;
import dev.aleksey.survival.body.Injuries;
import dev.aleksey.survival.med.MedItems;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /survival, for tests (op level 2): status | heal | injure &lt;kind&gt; [part] | stress &lt;0-120&gt; | infection &lt;0-100&gt; | pain &lt;0-100&gt; |
 * down | passout | nowait | selftest. Each has its entry in commandmenu.json (the Command Menu mod's Survival tab).
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class SurvivalCommand {
    private static final List<String> KINDS = List.of("light_bleed", "heavy_bleed", "broken", "lost", "hurt", "acid", "concussion");
    private static final List<String> PARTS = Arrays.stream(BodyPart.values()).map(p -> p.id).toList();

    private SurvivalCommand() {}

    private interface Act { String run(ServerPlayer p, Body body) throws CommandSyntaxException; }

    private static final Map<String, List<Wear>> OUTFITS = new java.util.LinkedHashMap<>();
    static {
        OUTFITS.put("starter", List.of(Wear.T_SHIRT, Wear.SWEATPANTS, Wear.SNEAKERS, Wear.SCHOOL_BAG));
        OUTFITS.put("worker", List.of(Wear.BALL_CAP, Wear.WORK_JACKET, Wear.JEANS, Wear.WORK_GLOVES, Wear.HIKING_BOOTS, Wear.DUFFEL));
        OUTFITS.put("hiker", List.of(Wear.BEANIE, Wear.HOODIE, Wear.CARGO_PANTS, Wear.LEATHER_GLOVES, Wear.HIKING_BOOTS, Wear.CHEST_RIG, Wear.TOURIST_PACK));
        OUTFITS.put("soldier", List.of(Wear.LEATHER_JACKET, Wear.CARGO_PANTS, Wear.LEATHER_GLOVES, Wear.HIKING_BOOTS, Wear.CHEST_RIG, Wear.FIELD_PACK));
    }

    private static int act(CommandSourceStack src, Act act) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        if (!Body.tracks(p)) {
            src.sendFailure(Component.literal("Switch to survival first: in creative nothing happens to your body."));
            return 0;
        }
        String said = act.run(p, Body.of(p));
        src.sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("survival").requires(s -> s.hasPermission(2))
                .then(literal("status").executes(c -> act(c.getSource(), SurvivalCommand::status)))
                .then(literal("heal").executes(c -> act(c.getSource(), (p, b) -> {
                    if (b.down()) Down.standUp(p, b, p.getMaxHealth());
                    b.reset();
                    for (var ill : List.of(AlekseysSurvival.NICOTINE_SICK, AlekseysSurvival.DRUNK, AlekseysSurvival.RELAXED)) p.removeEffect(ill);
                    p.setForcedPose(null);
                    p.setHealth(p.getMaxHealth());
                    p.getFoodData().setFoodLevel(20);
                    MedItems.MEDS.values().forEach(i -> p.getCooldowns().removeCooldown(i.get()));
                    return "Healed. Both bars are empty and every medicine can be taken again.";
                })))
                .then(literal("injure").then(argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(KINDS, b))
                        .executes(c -> injure(c.getSource(), StringArgumentType.getString(c, "kind"), BodyPart.LEFT_LEG.id))
                        .then(argument("part", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(PARTS, b))
                                .executes(c -> injure(c.getSource(), StringArgumentType.getString(c, "kind"), StringArgumentType.getString(c, "part"))))))
                .then(literal("stress").then(argument("points", IntegerArgumentType.integer(0, Stress.MAX)).executes(c -> act(c.getSource(), (p, b) -> {
                    Stress.add(p, IntegerArgumentType.getInteger(c, "points") - b.stress);
                    return "Stress is " + (int) b.stress + ".";
                }))))
                .then(literal("infection").then(argument("points", IntegerArgumentType.integer(0, Infection.FULL)).executes(c -> act(c.getSource(), (p, b) -> {
                    Infection.cure(p, Infection.FULL);
                    Infection.add(p, IntegerArgumentType.getInteger(c, "points"), Infection.FULL);
                    return "Infection is " + (int) b.infection + ".";
                }))))
                .then(literal("pain").then(argument("points", IntegerArgumentType.integer(0, 100)).executes(c -> act(c.getSource(), (p, b) -> {
                    b.pain = IntegerArgumentType.getInteger(c, "points");
                    return "Pain is " + (int) b.pain + (b.painkiller > 0 ? ", but painkillers hide it." : ". It ebbs down to what your injuries cause.");
                }))))
                .then(literal("down").executes(c -> act(c.getSource(), (p, b) -> {
                    if (!b.down()) Down.knockDown(p, b);
                    return "Knocked down.";
                })))
                .then(literal("passout").executes(c -> act(c.getSource(), (p, b) -> {
                    PassOut.start(p, b);
                    return "Passing out.";
                })))
                .then(literal("nowait").executes(c -> act(c.getSource(), (p, b) -> {
                    b.waits.clear();
                    b.soloWait = 0;
                    MedItems.MEDS.values().forEach(i -> p.getCooldowns().removeCooldown(i.get()));
                    return "Every medicine can be taken again.";
                })))
                .then(literal("dress").then(argument("outfit", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(OUTFITS.keySet(), b))
                        .executes(c -> dress(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "outfit"), c.getSource()))))
                .then(literal("selftest").executes(c -> SelfTest.run(c.getSource()))));
    }

    /** What you wore, with everything in it, goes to your inventory or the ground. */
    private static int dress(ServerPlayer p, String outfit, CommandSourceStack src) {
        List<Wear> wears = OUTFITS.get(outfit);
        if (wears == null) {
            src.sendFailure(Component.literal("Outfits: " + String.join(", ", OUTFITS.keySet())));
            return 0;
        }
        for (Wear wear : wears) {
            ItemStack old = Worn.swap(p, wear.place, new ItemStack(Gear.CLOTHES.get(wear).get()));
            if (!old.isEmpty() && !p.getInventory().add(old)) p.drop(old, false);
        }
        src.sendSuccess(() -> Component.literal("You wear the " + outfit + " outfit. Open your inventory."), false);
        return 1;
    }

    private static int injure(CommandSourceStack src, String kind, String partId) throws CommandSyntaxException {
        if (!KINDS.contains(kind) || !PARTS.contains(partId)) {
            src.sendFailure(Component.literal("Injuries: " + String.join(", ", KINDS) + ". Parts: " + String.join(", ", PARTS)));
            return 0;
        }
        BodyPart part = BodyPart.values()[PARTS.indexOf(partId)];
        return act(src, (p, b) -> {
            switch (kind) {
                case "light_bleed" -> b.bleed(part, Body.LIGHT);
                case "heavy_bleed" -> b.bleed(part, Body.HEAVY);
                case "broken" -> b.breakBone(part);
                case "lost" -> b.damage(part, part.max());
                case "acid" -> Injuries.acid(p, b, part, Component.translatable("message.alekseyssurvival.by_acid"));
                case "concussion" -> Injuries.concuss(p, b, Component.translatable("message.alekseyssurvival.by_command"));
                default -> { for (BodyPart each : BodyPart.values()) b.damage(each, b.part(each).health() * 0.6f); }
            }
            return kind.equals("hurt") ? "Every part is badly hurt." : kind.equals("concussion") ? "You have a concussion." : "You now have: " + kind.replace('_', ' ') + ", " + partId.replace('_', ' ') + ".";
        });
    }

    private static String status(ServerPlayer p, Body b) {
        StringBuilder s = new StringBuilder(String.format(Locale.ROOT, "Hearts %.1f of %.0f. Stress %.1f (%+.1f a minute). Infection %.1f. Pain %.0f, painkillers %d s, concussion %d s.",
                p.getHealth() / 2, p.getMaxHealth() / 2, b.stress, Stress.trend(p, b), b.infection, b.pain, b.painkiller / 20, b.concussion / 20));
        for (BodyPart part : BodyPart.values()) {
            Body.State st = b.part(part);
            s.append(String.format(Locale.ROOT, " %s %.1f/%.0f%s%s%s.", part.id, st.health(), part.max(),
                    st.bleed() == Body.HEAVY ? " heavy bleed" : st.bleed() == Body.LIGHT ? " light bleed" : "", st.broken() ? " broken" : "", st.burning() ? " acid" : st.burned() ? " burned" : ""));
        }
        b.waits.forEach((med, left) -> s.append(" Next ").append(med).append(" in ").append(left / 20).append(" s."));
        return s.toString();
    }
}
