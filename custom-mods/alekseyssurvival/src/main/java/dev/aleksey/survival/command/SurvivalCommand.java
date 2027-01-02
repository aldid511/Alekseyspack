package dev.aleksey.survival.command;

import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.gear.Carry;
import dev.aleksey.survival.gear.Grid;
import dev.aleksey.survival.gear.Load;
import dev.aleksey.survival.gear.Wear;
import dev.aleksey.survival.gear.WearItem;
import dev.aleksey.survival.gear.Gear;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.PlateItem;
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
 * down | passout | nowait | dress &lt;outfit&gt; | wear &lt;piece&gt; | wardrobe | packed |
 * weigh [all] | selftest. Each has its entry in commandmenu.json (the Command Menu mod's Survival tab).
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class SurvivalCommand {
    private static final List<String> KINDS = List.of("light_bleed", "heavy_bleed", "broken", "lost", "hurt", "acid", "concussion");
    private static final List<String> PARTS = Arrays.stream(BodyPart.values()).map(p -> p.id).toList();

    private SurvivalCommand() {}

    private interface Act { String run(ServerPlayer p, Body body) throws CommandSyntaxException; }

    private static final Map<String, List<String>> OUTFITS = new java.util.LinkedHashMap<>();
    static {
        OUTFITS.put("starter", List.of("t_shirt", "sweatpants", "sneakers", "school_bag"));
        OUTFITS.put("worker", List.of("ball_cap", "work_jacket", "jeans", "work_gloves", "hiking_boots", "duffel"));
        OUTFITS.put("hiker", List.of("beanie", "hoodie", "cargo_pants", "leather_gloves", "hiking_boots", "chest_rig", "tourist_pack"));
        OUTFITS.put("soldier", List.of("leather_jacket", "cargo_pants", "leather_gloves", "hiking_boots", "chest_rig", "field_pack"));
        OUTFITS.put("builder", List.of("hard_hat", "work_jacket", "work_pants", "work_gloves", "work_boots", "daypack"));
        OUTFITS.put("doctor", List.of("scrubs", "sweatpants", "sneakers", "school_bag"));
        OUTFITS.put("prisoner", List.of("prison_shirt", "sweatpants", "sneakers"));
        OUTFITS.put("cyclist", List.of("bike_helmet", "denim_jacket", "jeans", "mechanic_gloves", "sneakers", "daypack"));
        OUTFITS.put("riot", List.of("riot_helmet", "riot_suit", "softshell", "combat_pants", "tactical_gloves", "combat_boots"));
        OUTFITS.put("heavy_riot", List.of("heavy_combat_helmet", "heavy_riot_suit", "softshell", "heavy_combat_pants", "armored_gloves", "assault_boots"));
        for (int tier = 1; tier <= 5; tier++) OUTFITS.put("h" + tier, List.of()); // the best armor of that tier
    }
    private static final int ROOM = 27;

    private static List<ItemStack> outfit(String name) {
        if (name.matches("h[1-5]")) return Arrays.stream(Place.values()).map(place -> Gear.armor(place, name.charAt(1) - '0')).filter(s -> !s.isEmpty()).toList();
        return OUTFITS.get(name).stream().map(Gear::stack).toList();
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
                .then(literal("wear").then(argument("piece", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Wear.all().stream().map(w -> w.id), b))
                        .executes(c -> wear(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "piece"), c.getSource()))))
                .then(literal("wardrobe").executes(c -> wardrobe(c.getSource().getPlayerOrException(), c.getSource())))
                .then(literal("packed").executes(c -> packed(c.getSource().getPlayerOrException(), c.getSource())))
                .then(literal("weigh").executes(c -> weigh(c.getSource().getPlayerOrException(), c.getSource()))
                        .then(literal("all").executes(c -> weighAll(c.getSource()))))
                .then(literal("selftest").executes(c -> SelfTest.run(c.getSource()))));
    }

    /** What you wore, with everything in it, goes to your inventory or the ground. */
    private static int dress(ServerPlayer p, String outfit, CommandSourceStack src) {
        if (!OUTFITS.containsKey(outfit)) {
            src.sendFailure(Component.literal("Outfits: " + String.join(", ", OUTFITS.keySet())));
            return 0;
        }
        List<ItemStack> pieces = outfit(outfit);
        // what the outfit has nothing for comes off, or a doctor would still wear the riot suit
        for (Place place : Place.values())
            if (pieces.stream().noneMatch(piece -> ((WearItem) piece.getItem()).wear.place == place)) putOn(p, place, ItemStack.EMPTY);
        pieces.forEach(piece -> putOn(p, piece));
        src.sendSuccess(() -> Component.literal("You wear the " + outfit + " outfit. Open your inventory."), false);
        return 1;
    }

    private static void putOn(ServerPlayer p, ItemStack piece) { putOn(p, ((WearItem) piece.getItem()).wear.place, piece); }

    private static void putOn(ServerPlayer p, Place place, ItemStack piece) {
        ItemStack old = Worn.swap(p, place, piece);
        if (!old.isEmpty() && !p.getInventory().add(old)) p.drop(old, false);
    }

    /** One piece by name; a plate goes into the carrier you wear. */
    private static int wear(ServerPlayer p, String id, CommandSourceStack src) {
        Wear wear = Wear.all().stream().filter(w -> w.id.equals(id)).findAny().orElse(null);
        ItemStack carrier = Worn.get(p, Place.BODY);
        if (wear == null || wear.place == null && !PlateItem.holder(carrier)) {
            src.sendFailure(Component.literal(wear == null ? "There is no piece called " + id + "." : "Put on a plate carrier first."));
            return 0;
        }
        if (wear.place == null) PlateItem.put(carrier, Gear.stack(wear));
        else putOn(p, Gear.stack(wear));
        src.sendSuccess(() -> Component.literal("You wear: ").append(Gear.stack(wear).getHoverName()), false);
        return 1;
    }

    /** Barrels in front of you with one of every piece: tops and pants, small things, armor, backpacks. */
    private static int wardrobe(ServerPlayer p, CommandSourceStack src) {
        List<List<Wear>> barrels = new java.util.ArrayList<>();
        for (List<Place> places : List.of(List.of(Place.TOP, Place.PANTS), List.of(Place.HEAD, Place.GLOVES, Place.SHOES), List.of(Place.BACK)))
            barrels.add(Wear.all().stream().filter(w -> w.place != null && places.contains(w.place)).toList());
        barrels.add(2, Wear.all().stream().filter(w -> w.place == null || w.place == Place.BODY).toList());
        var level = p.serverLevel();
        var ahead = p.getDirection();
        var at = p.blockPosition().relative(ahead, 2).relative(ahead.getCounterClockWise());
        for (List<Wear> wears : barrels) {
            level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, net.minecraft.core.Direction.UP));
            if (level.getBlockEntity(at) instanceof net.minecraft.world.Container box) for (int i = 0; i < Math.min(ROOM, wears.size()); i++) box.setItem(i, Gear.stack(wears.get(i)));
            at = at.relative(ahead.getClockWise());
        }
        src.sendSuccess(() -> Component.literal("Four barrels, left to right: tops and pants; hats, gloves and shoes; rigs, armor and plates; backpacks."), false);
        return 1;
    }

    /** A rig and a tourist pack with one of every size in them, to try moving and turning things. */
    private static int packed(ServerPlayer p, CommandSourceStack src) {
        ItemStack rig = Gear.stack("chest_rig"), pack = Gear.stack("tourist_pack");
        fill(rig, List.of(tacz("modern_kinetic_gun", "GunId", "glock_17", 1), tacz("ammo", "AmmoId", "9mm", 99), new ItemStack(MedItems.MEDS.get(dev.aleksey.survival.med.Med.MEDKIT).get()),
                new ItemStack(MedItems.MEDS.get(dev.aleksey.survival.med.Med.BANDAGE).get(), 4)));
        fill(pack, List.of(tacz("modern_kinetic_gun", "GunId", "ak47", 1), tacz("modern_kinetic_gun", "GunId", "deagle", 1), new ItemStack(net.minecraft.world.item.Items.IRON_SWORD),
                new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE), Gear.stack("combat_helmet"), tacz("ammo", "AmmoId", "762x39", 99), new ItemStack(net.minecraft.world.item.Items.BREAD, 12)));
        putOn(p, rig);
        putOn(p, pack);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "You wear a packed rig and backpack, %.1f kg in all. Open your inventory; R turns what you hold.", Load.kg(p))), false);
        return 1;
    }

    private static void fill(ItemStack bag, List<ItemStack> things) {
        Grid grid = new Grid(bag);
        for (ItemStack s : things) if (!s.isEmpty()) grid.insert(s);
        grid.save(bag);
    }

    /** A gun, rounds or an attachment of TaCZ, or nothing without that mod. */
    static ItemStack tacz(String item, String key, String id, int count) {
        var found = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tacz", item));
        if (found.isEmpty()) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(found.get(), count);
        if (count > 1) stack.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 99);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putString(key, "tacz:" + id);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(data));
        return stack;
    }

    private static int weigh(ServerPlayer p, CommandSourceStack src) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) {
            src.sendFailure(Component.literal("Take something in your hand first."));
            return 0;
        }
        Carry c = Carry.of(held);
        src.sendSuccess(() -> held.getHoverName().copy().append(String.format(Locale.ROOT, ": %.3f kg each, %.2f kg in your hand. In a bag it takes %d x %d, at most %d in one place. You carry %.1f kg that count.",
                Carry.one(held), Carry.kg(held), c.width(), c.height(), Carry.most(held), Load.kg(p))), false);
        return 1;
    }

    /** Every item of the pack with its numbers, into a file to sort in a spreadsheet. "guess" = weighed by kind, no rule fits it. */
    private static int weighAll(CommandSourceStack src) {
        StringBuilder out = new StringBuilder("item,width,height,most,kg,kg_full,guess\n");
        int guessed = 0, all = 0;
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            ItemStack s = new ItemStack(item);
            if (s.isEmpty()) continue;
            Carry c = Carry.of(s);
            boolean guess = c.kg() < 0 && !(item instanceof WearItem) && !(item instanceof dev.aleksey.survival.gear.PlateItem);
            if (guess) guessed++;
            all++;
            out.append(String.format(Locale.ROOT, "%s,%d,%d,%d,%.3f,%.2f,%s%n", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item), c.width(), c.height(), Carry.most(s),
                    Carry.one(s), Carry.one(s) * Carry.most(s), guess ? "guess" : ""));
        }
        try {
            java.nio.file.Files.writeString(net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("item-weights.csv"), out);
        } catch (java.io.IOException e) {
            src.sendFailure(Component.literal("Could not write item-weights.csv: " + e));
            return 0;
        }
        String said = all + " items, " + guessed + " weighed by kind. Written to item-weights.csv in the game's folder.";
        src.sendSuccess(() -> Component.literal(said), false);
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
