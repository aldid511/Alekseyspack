package dev.aleksey.survival.command;

import com.mojang.authlib.GameProfile;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.bars.PassOut;
import dev.aleksey.survival.bars.Stress;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.body.Down;
import dev.aleksey.survival.body.Hits;
import dev.aleksey.survival.body.Injuries;
import dev.aleksey.survival.gear.Gear;
import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.Carry;
import dev.aleksey.survival.gear.Grid;
import dev.aleksey.survival.gear.Load;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.PlateItem;
import dev.aleksey.survival.gear.Pockets;
import dev.aleksey.survival.gear.Protection;
import dev.aleksey.survival.gear.Wear;
import dev.aleksey.survival.gear.WearItem;
import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.gear.Pickup;
import dev.aleksey.survival.inv.OpenSlots;
import dev.aleksey.survival.world.Corpse;
import dev.aleksey.survival.world.DroppedGear;
import dev.aleksey.survival.world.PileBlock;
import dev.aleksey.survival.world.PileEntity;
import dev.aleksey.survival.world.Piles;
import dev.aleksey.survival.world.Searched;
import dev.aleksey.survival.world.Things;
import dev.aleksey.survival.med.Carried;
import dev.aleksey.survival.med.Med;
import dev.aleksey.survival.med.Need;
import dev.aleksey.survival.med.Treatment;
import dev.aleksey.survival.med.MedItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * /survival selftest: runs a pretend survival player through hits, medicine, both bars, the ground and passing out, with
 * every mod of the pack in place. The server smoke test calls it, because nobody is online there.
 */
final class SelfTest {
    private final List<String> failed = new ArrayList<>();
    private int count;
    private final ServerLevel level;
    private final Vec3 at;
    private final Set<Mob> before;

    private SelfTest(ServerLevel level, Vec3 at) {
        this.level = level;
        this.at = at;
        this.before = new HashSet<>(mobs());
    }

    static int run(CommandSourceStack src) {
        SelfTest t = new SelfTest(src.getLevel(), src.getPosition());
        try {
            t.all();
        } catch (RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().error("[alekseyssurvival] self test", e);
            Throwable cause = e;
            while (cause.getCause() != null) cause = cause.getCause();
            StackTraceElement[] trace = cause.getStackTrace();
            t.count++;
            t.failed.add("stopped by " + cause + " at " + java.util.Arrays.toString(java.util.Arrays.copyOf(trace, Math.min(6, trace.length))));
        }
        String said = "Self test: " + (t.count - t.failed.size()) + " of " + t.count + " passed." + (t.failed.isEmpty() ? "" : " FAILED: " + String.join("; ", t.failed));
        src.sendSuccess(() -> Component.literal(said), false);
        return t.failed.isEmpty() ? 1 : 0;
    }

    private void check(String what, boolean ok, Object... seen) {
        count++;
        if (!ok) failed.add(what + (seen.length == 0 ? "" : " (" + java.util.Arrays.toString(seen) + ")"));
    }

    /** A real survival player with no one behind it: nothing it is sent goes anywhere. */
    private ServerPlayer player() {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "SurvivalTest");
        ServerPlayer p = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        Connection nobody = new Connection(PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(nobody); // other mods ask the channel what the client can receive
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(nobody);
        p.connection = new ServerGamePacketListenerImpl(level.getServer(), nobody, p, CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
            @Override public void teleport(double x, double y, double z, float yaw, float pitch) { p.absMoveTo(x, y, z, yaw, pitch); }
        };
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.setPos(at);
        p.setNoGravity(true);
        ticks(p, 70); // a new player can't be hurt for 3 seconds
        return p;
    }

    private static void ticks(ServerPlayer p, int n) {
        for (int i = 0; i < n && p.isAlive(); i++) {
            p.tickCount++; // the level counts, not the player
            p.tick();
            p.doTick();
        }
    }

    private static void hit(ServerPlayer p, LivingEntity by, float damage) {
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().mobAttack(by), damage);
    }

    private static boolean take(ServerPlayer p, Med med) {
        if (med.refusal(p) != null) return false;
        ItemStack stack = new ItemStack(MedItems.MEDS.get(med).get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.finishUsingItem(p.level(), p);
        return stack.isEmpty();
    }

    private static float partsLost(Body b) {
        float sum = 0;
        for (BodyPart part : BodyPart.values()) sum += part.max() - b.part(part).health();
        return sum;
    }

    private void all() {
        LivingEntity zombie = EntityType.ZOMBIE.create(level);
        zombie.setPos(at.add(1, 0, 0));
        hits(zombie);
        falls();
        heavy(zombie);
        clothes(zombie);
        armor(zombie);
        medicine();
        treating();
        hearts();
        bars();
        clear(); // whoever rose in the last test keeps you from getting up alone
        ground(zombie);
        passingOut();
        saving();
        bodies();
        ground();
        zombie.discard();
        clear();
    }

    /** Removes what this test brought here: the herd that gathered, and what rose. */
    private void clear() {
        for (Mob m : mobs()) if (!before.contains(m)) m.discard();
    }

    private List<Mob> mobs() {
        return level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(80), m -> m.getType().is(Hits.INFECTS) || m.getType().is(Hits.INFECTS_A_LITTLE));
    }

    private void hits(LivingEntity zombie) {
        ServerPlayer p = player();
        Body b = Body.of(p);
        int limb = 0, middle = 0, bled = 0;
        float softest = 1, hardest = 0;
        for (int i = 0; i < 200; i++) {
            b.reset();
            p.setHealth(20);
            hit(p, zombie, 4);
            float hearts = 20 - p.getHealth(), parts = partsLost(b);
            if (parts <= 0) continue;
            boolean onLimb = false;
            for (BodyPart part : BodyPart.values()) if (part.limb() && b.part(part).health() < part.max()) onLimb = true;
            if (onLimb) limb++; else middle++;
            softest = Math.min(softest, hearts / parts);
            hardest = Math.max(hardest, hearts / parts);
            if (b.bleeding()) bled++;
        }
        check("every hit lands on a part", limb + middle == 200, limb, middle);
        check("limbs are hit about 4 in 10", limb > 50 && limb < 120, limb);
        check("a limb softens a hit, the chest does not", Math.abs(softest - SurvivalConfig.LIMB_SHARE.get()) < 0.05 && Math.abs(hardest - 1) < 0.05, softest, hardest);
        check("some hits bleed on bare skin", bled > 40 && bled < 110, bled);
        p.hurt(p.damageSources().starve(), 1);
        b.reset();
        p.setHealth(20);
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().magic(), 3);
        check("poison and magic only cost hearts", partsLost(b) == 0 && p.getHealth() < 20, partsLost(b), p.getHealth());
        p.discard();
    }

    /** Clothes open slots and keep things out, their contents go with them, and they take a little of a hit. */
    private void clothes(LivingEntity zombie) {
        ServerPlayer p = player();
        var inv = p.getInventory();
        ItemStack stone = new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64);
        for (int i = 0; i < 40; i++) inv.add(stone.copy());
        check("without clothes the hotbar and one row are open", filled(p) == 18, filled(p));
        inv.clearContent();
        for (String id : List.of("hoodie", "jeans", "chest_rig", "tourist_pack")) Worn.swap(p, Wear.of(id).place, Gear.stack(id));
        for (int i = 0; i < 40; i++) inv.add(stone.copy());
        check("a hoodie and jeans open eight more", filled(p) == 26, filled(p));
        ItemStack hoodie = Worn.swap(p, Place.TOP, ItemStack.EMPTY);
        check("what is in a hoodie goes with it", filled(p) == 22 && Pockets.stream(hoodie).mapToInt(ItemStack::getCount).sum() == 256, filled(p));
        Worn.swap(p, Place.TOP, hoodie);
        check("and comes back with it", filled(p) == 26 && Pockets.stream(hoodie).findAny().isEmpty(), filled(p));
        Grid pack = new Grid(Worn.get(p, Place.BACK));
        int in = 0;
        while (pack.insert(new ItemStack(net.minecraft.world.item.Items.BREAD, 64)).isEmpty() && in < 99) in++;
        check("a tourist pack holds its 24 stacks", in == 24, in);
        check("no bag goes into a bag", !new Grid(Gear.stack("tourist_pack")).insert(Gear.stack("school_bag")).isEmpty());
        ItemStack jeans = Gear.stack("jeans");
        check("empty clothes go into a bag", new Grid(Gear.stack("tourist_pack")).insert(jeans.copy()).isEmpty());
        jeans.set(Gear.POCKETS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(stone.copy())));
        check("clothes with full pockets don't", !new Grid(Gear.stack("tourist_pack")).insert(jeans.copy()).isEmpty());
        inv.items.set(Pockets.TOP, jeans);
        inv.items.set(Pockets.TOP + 1, Gear.stack("jeans"));
        hoodie = Worn.swap(p, Place.TOP, ItemStack.EMPTY);
        check("nor into the pockets of others, empty ones do", inv.items.get(Pockets.TOP) == jeans && inv.items.get(Pockets.TOP + 1).isEmpty()
                && Pockets.stream(hoodie).filter(s -> s.getItem() instanceof WearItem).count() == 1, inv.items.get(Pockets.TOP));
        hoodie.set(Gear.POCKETS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.Collections.nCopies(3, stone.copy())));
        inv.items.set(Pockets.TOP, ItemStack.EMPTY);
        Worn.swap(p, Place.TOP, hoodie);
        pack.save(Worn.get(p, Place.BACK));
        check("the pack's contents weigh, the pockets' don't", Load.kg(p) > 70 && Load.kg(p) < 80, Load.kg(p));
        float bare = 0, dressed = 0;
        for (BodyPart part : BodyPart.values()) dressed += Protection.damage(p, part, zombie, false);
        for (Place place : Place.values()) Worn.setRaw(p, place, ItemStack.EMPTY);
        for (BodyPart part : BodyPart.values()) bare += Protection.damage(p, part, zombie, false);
        check("clothes take a little of the damage", bare == 7 && dressed < 6.9 && dressed > 6, bare, dressed);
        inv.clearContent();
        sizes();
        // ripping: slot 36 of the own menu is the first of the hotbar
        ItemStack full = Gear.stack("hoodie");
        full.set(Gear.POCKETS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 5))));
        inv.items.set(0, full);
        new GearAction(GearAction.Kind.RIP, GearAction.SLOT, 36, 0, false).run(p);
        check("a hoodie rips into three cloth strips and what was in it", inv.countItem(Gear.CLOTH_STRIP.get()) == 3 && inv.countItem(net.minecraft.world.item.Items.GOLD_INGOT) == 5
                && inv.countItem(Gear.stack("hoodie").getItem()) == 0, inv.countItem(Gear.CLOTH_STRIP.get()), inv.countItem(net.minecraft.world.item.Items.GOLD_INGOT));
        inv.clearContent();
        inv.items.set(0, Gear.stack("plate_carrier"));
        new GearAction(GearAction.Kind.RIP, GearAction.SLOT, 36, 0, false).run(p);
        check("armor does not rip", inv.countItem(Gear.stack("plate_carrier").getItem()) == 1);
        inv.clearContent();
        p.discard();
    }

    /** Big things take more cells, rounds fill a cell with fewer, and every item in the game weighs something and fits some bag. */
    private void sizes() {
        ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD), pickaxe = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
        Grid bag = new Grid(Gear.stack("school_bag")); // 3 x 3
        for (int i = 0; i < 3; i++) check("a sword fits beside the last", bag.insert(sword).isEmpty(), i);
        check("three swords fill a school bag", !bag.insert(new ItemStack(net.minecraft.world.item.Items.BREAD)).isEmpty() && bag.items().size() == 3, bag.items());
        Grid rig = new Grid(Gear.stack("chest_rig")); // 4 x 2
        check("a sword lies down in a rig", rig.insert(sword).isEmpty() && rig.items().getFirst().turned() && rig.at(2, 0) != null && rig.at(3, 0) == null, rig.items());
        check("and doesn't stand in it", !rig.fits(sword, 3, 0, false));
        check("a helmet no longer fits there", !rig.insert(Gear.stack("combat_helmet")).isEmpty());
        check("taking it out frees every cell", rig.take(rig.items().getFirst(), 1).is(sword.getItem()) && rig.insert(Gear.stack("combat_helmet")).isEmpty());
        Grid tools = new Grid(new ItemStack(Gear.BAGS.get(dev.aleksey.survival.gear.WorkBag.TOOL).get()));
        int n = 0;
        while (n < 99 && tools.insert(pickaxe).isEmpty()) n++;
        check("a tool bag holds nine tools", n == 9, n);
        // packed when everything was 1 x 1: three swords side by side in the last row, and bread
        ItemStack old = Gear.stack("tourist_pack");
        var placed = new ArrayList<dev.aleksey.survival.gear.GridContents.Placed>();
        for (int x = 0; x < 3; x++) placed.add(new dev.aleksey.survival.gear.GridContents.Placed(x, 3, false, sword.copy()));
        placed.add(new dev.aleksey.survival.gear.GridContents.Placed(0, 0, false, new ItemStack(net.minecraft.world.item.Items.BREAD, 5)));
        old.set(Gear.GRID.get(), new dev.aleksey.survival.gear.GridContents(placed));
        Grid sorted = new Grid(old);
        check("an old bag is packed anew and loses nothing", sorted.items().size() == 4 && sorted.items().stream().allMatch(i -> i.y() + i.height() <= 4 && sorted.at(i.x(), i.y()) == i), sorted.items());
        ItemStack rounds = SurvivalCommand.tacz("ammo", "AmmoId", "762x39", 99), pistol = SurvivalCommand.tacz("modern_kinetic_gun", "GunId", "glock_17", 1);
        if (!rounds.isEmpty()) {
            Grid ammo = new Grid(Gear.stack("school_bag"));
            check("a hundred rifle rounds take two cells", ammo.insert(rounds).isEmpty() && ammo.items().size() == 2, ammo.items());
            ItemStack hand = new Grid(Gear.stack("school_bag")).put(rounds, 0, 0, false, 99);
            check("by hand fifty go into a cell", hand.getCount() == 49, hand.getCount());
            check("pistol rounds take one", Carry.most(SurvivalCommand.tacz("ammo", "AmmoId", "9mm", 99)) == 99);
            check("a pistol is two wide and weighs its own", Carry.of(pistol).width() == 2 && Carry.of(pistol).height() == 1 && Math.abs(Carry.kg(pistol) - 1) < 0.01, Carry.of(pistol));
        }
        List<String> wrong = new ArrayList<>();
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            ItemStack s = new ItemStack(item);
            if (s.isEmpty()) continue;
            Carry c = Carry.of(s);
            if (!(Carry.one(s) > 0) || Carry.most(s) < 1 || Math.max(c.width(), c.height()) > 3) wrong.add(item + " " + c);
        }
        check("every item weighs something and is at most 3 cells long", wrong.isEmpty(), wrong);
    }

    /** Every piece can be worn, and armor of a tier stops what balancing.md says, with a plate that breaks and can be swapped. */
    private void armor(LivingEntity zombie) {
        ServerPlayer p = player();
        for (Wear w : Wear.all()) {
            if (w.place == null) continue;
            ItemStack piece = Gear.stack(w);
            check(w.id + " fits its place", Worn.placeOf(p, piece) == w.place, Worn.placeOf(p, piece));
            Worn.swap(p, w.place, piece);
            check(w.id + " is worn", Worn.get(p, w.place).is(piece.getItem()));
        }
        int tier = dev.aleksey.survival.SurvivalHooks.get().attackerTier(zombie);
        double before = 0;
        for (int t = 1; t <= 5; t++) {
            for (Place place : Place.values()) Worn.setRaw(p, place, Gear.armor(place, t));
            double stopped = 0;
            for (BodyPart part : BodyPart.values()) stopped += part.hitShare * (1 - Protection.damage(p, part, zombie, false));
            check("armor of tier " + t + " stops more than the one before", stopped > before && stopped < 60, tier, stopped);
            before = stopped;
        }
        // one plate carrier by hand
        for (Place place : Place.values()) Worn.setRaw(p, place, ItemStack.EMPTY);
        Worn.setRaw(p, Place.BODY, Gear.stack("plate_carrier"));
        float empty = Protection.damage(p, BodyPart.CHEST, null, true);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Gear.stack("steel_plate"));
        ItemStack left = p.getMainHandItem().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND).getObject();
        ItemStack carrier = Worn.get(p, Place.BODY);
        float full = Protection.damage(p, BodyPart.CHEST, null, true);
        check("a plate goes into the carrier and stops bullets", left.isEmpty() && PlateItem.in(carrier).is(Gear.stack("steel_plate").getItem()) && full < empty - 0.3f, empty, full);
        check("but not on the arms", Protection.damage(p, BodyPart.LEFT_ARM, null, true) == 1);
        check("and weighs", Math.abs(Load.kg(p) - Wear.of("plate_carrier").kg - Wear.of("steel_plate").kg) < 0.01, Load.kg(p));
        for (int i = 0; i < Wear.of("steel_plate").lasts + 5; i++) Protection.wear(p, BodyPart.CHEST);
        check("it breaks and stops nothing, the carrier still does", Protection.damage(p, BodyPart.CHEST, null, true) == empty, Protection.damage(p, BodyPart.CHEST, null, true));
        ItemStack old = PlateItem.swap(carrier, Gear.stack("ceramic_plate"));
        check("a new plate gives the broken one back", WearItem.wornOut(old) && Protection.damage(p, BodyPart.CHEST, null, true) < full, old);
        Worn.setRaw(p, Place.BODY, Gear.stack("riot_suit"));
        check("a riot suit covers arms and legs, not the head", Protection.damage(p, BodyPart.LEFT_LEG, null, false) < 0.4f && Protection.damage(p, BodyPart.RIGHT_ARM, null, false) < 0.4f
                && Protection.damage(p, BodyPart.HEAD, null, false) == 1);
        Worn.setRaw(p, Place.BODY, ItemStack.EMPTY);
        p.getInventory().clearContent();
        p.discard();
    }

    /** The body tab's list says the same as the medicines do, and the heal key takes the right one from the rig, never the backpack. */
    private void treating() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        for (Need need : Need.values()) for (Med med : need.meds) {
            b.reset();
            switch (need) {
                case HEAVY_BLEED -> b.bleed(BodyPart.CHEST, Body.HEAVY);
                case LIGHT_BLEED -> b.bleed(BodyPart.CHEST, Body.LIGHT);
                case LOST -> b.damage(BodyPart.LEFT_ARM, 1000);
                case BROKEN -> b.breakBone(BodyPart.LEFT_LEG);
                case BURN -> Injuries.acid(p, b, BodyPart.CHEST, Component.literal("test"));
                case CONCUSSION -> Injuries.concuss(p, b, Component.literal("test"));
                case PAIN -> b.pain = 50;
                case HURT -> b.damage(BodyPart.CHEST, 10);
                case INFECTION -> b.infection = 40;
                case STRESS -> b.stress = 60;
            }
            check(med.id + " treats " + need.id, med.refusal(p) == null, med.refusal(p));
        }
        b.reset();
        Worn.swap(p, Place.BODY, Gear.stack("chest_rig"));
        Worn.swap(p, Place.BACK, Gear.stack("school_bag"));
        put(p, Place.BACK, Med.STERILE_GAUZE);
        put(p, Place.BODY, Med.BANDAGE);
        put(p, Place.BODY, Med.TOURNIQUET);
        b.bleed(BodyPart.CHEST, Body.HEAVY);
        b.bleed(BodyPart.LEFT_ARM, Body.LIGHT);
        b.bleed(BodyPart.RIGHT_LEG, Body.LIGHT);
        check("the heal key ties off a heavy bleed first, from the rig", Treatment.choose(p) == Med.TOURNIQUET, Treatment.choose(p));
        new Treatment.Request(Med.BANDAGE.ordinal(), BodyPart.RIGHT_LEG.ordinal()).run(p);
        ticks(p, Med.BANDAGE.useTicks() + 2);
        check("a picked bandage closes the picked wound", b.part(BodyPart.RIGHT_LEG).bleed() == Body.NONE && b.part(BodyPart.LEFT_ARM).bleed() == Body.LIGHT, b.part(BodyPart.RIGHT_LEG).bleed(), b.part(BodyPart.LEFT_ARM).bleed());
        check("and is used up", !Carried.count(p, true).containsKey(Med.BANDAGE) && Carried.count(p, true).size() == 2, Carried.count(p, true));
        for (Place place : Place.values()) Worn.setRaw(p, place, ItemStack.EMPTY);
        p.discard();
    }

    private static void put(ServerPlayer p, Place place, Med med) {
        Grid grid = new Grid(Worn.get(p, place));
        grid.insert(new ItemStack(MedItems.MEDS.get(med).get()));
        grid.save(Worn.get(p, place));
    }

    private static int filled(ServerPlayer p) { return (int) p.getInventory().items.stream().filter(s -> !s.isEmpty()).count(); }

    private void falls() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        int broken = 0, low = 0;
        for (int i = 0; i < 60; i++) {
            b.reset();
            p.setHealth(20);
            p.invulnerableTime = 0;
            p.fallDistance = 4.5f;
            p.causeFallDamage(4.5f, 1f, p.damageSources().fall());
            if (b.broken()) low++;
            b.reset();
            p.setHealth(20);
            p.invulnerableTime = 0;
            p.fallDistance = 10f;
            p.causeFallDamage(10f, 1f, p.damageSources().fall());
            if (b.broken()) broken++;
        }
        check("a short fall breaks nothing, a long one often does", low == 0 && broken > 25, low, broken);
        b.reset();
        p.setHealth(20);
        double speed = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        b.breakBone(BodyPart.LEFT_LEG);
        ticks(p, 1);
        double limp = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        check("a broken leg slows you by about a third, no more", limp < speed * 0.75 && limp > speed * 0.65, speed, limp);
        b.painkiller = 100;
        ticks(p, 1);
        double eased = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        check("painkillers ease the limp", eased > speed * 0.85 && eased < speed, speed, eased);
        b.reset();
        b.damage(BodyPart.LEFT_LEG, 1000);
        b.damage(BodyPart.RIGHT_LEG, 1000);
        ticks(p, 1);
        double crawl = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        check("two lost legs still walk", crawl > speed * 0.4, speed, crawl);
        b.reset();
        double mining = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED);
        b.damage(BodyPart.LEFT_ARM, BodyPart.LEFT_ARM.max() * 0.6f);
        ticks(p, 1);
        double weak = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED);
        b.damage(BodyPart.LEFT_ARM, 1000);
        ticks(p, 1);
        double lost = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED);
        check("a badly hurt arm mines slower, a lost one much slower", weak < mining * 0.85 && lost < mining * 0.55, mining, weak, lost);
        b.reset();
        ticks(p, 1);
        check("and healed it is as fast as before", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED) == mining);
        p.discard();
    }

    /** Broken arms, concussions, acid and pain: what causes them, what they do, what helps. */
    private void heavy(LivingEntity zombie) {
        ServerPlayer p = player();
        Body b = Body.of(p);
        LivingEntity ravager = EntityType.RAVAGER.create(level);
        ravager.setPos(at.add(1, 0, 0));
        int arms = 0, heads = 0, weak = 0;
        for (int i = 0; i < 400; i++) {
            b.reset();
            p.setHealth(20);
            hit(p, ravager, 6);
            if (b.part(BodyPart.LEFT_ARM).broken() || b.part(BodyPart.RIGHT_ARM).broken()) arms++;
            if (b.concussion > 0) heads++;
            b.reset();
            p.setHealth(20);
            hit(p, zombie, 4);
            if (b.broken() || b.concussion > 0) weak++;
        }
        check("heavy hits break arms", arms > 12 && arms < 65, arms);
        check("and cause concussions", heads > 8 && heads < 50, heads);
        check("a plain zombie does neither", weak == 0, weak);
        ravager.discard();
        b.reset();
        p.setHealth(20);
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().explosion(null, null), 14);
        check("a close blast causes a concussion", b.concussion > 0, b.concussion);
        b.reset();
        p.setHealth(20);
        Injuries.concuss(p, b, Component.literal("test"));
        ticks(p, SurvivalConfig.CONCUSSION_SECONDS.get() * 20 + 1);
        check("which wears off", b.concussion == 0, b.concussion);

        b.reset();
        p.setHealth(20);
        ticks(p, 1);
        double hits = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        b.breakBone(BodyPart.RIGHT_ARM);
        ticks(p, 21);
        double weaker = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        check("a broken arm hits weaker", weaker < hits * 0.8 && weaker > hits * 0.6, hits, weaker);
        check("and hurts", b.painFelt() == SurvivalConfig.PAIN_BROKEN.get().floatValue(), b.painFelt());
        check("painkillers hide the pain", take(p, Med.PAINKILLERS) && b.painFelt() == 0 && b.pain > 0, b.painFelt(), b.pain);
        b.painkiller = 0;
        check("a splint mends the arm", take(p, Med.SPLINT) && !b.broken());
        ticks(p, 400);
        check("and then the pain ebbs away", b.pain == 0, b.pain);

        b.reset();
        p.setHealth(20);
        Injuries.acid(p, b, BodyPart.CHEST, Component.literal("test"));
        ticks(p, SurvivalConfig.ACID_SECONDS.get() * 20 + 20);
        float chest = BodyPart.CHEST.max() - b.part(BodyPart.CHEST).health();
        check("acid eats at the part and the hearts for a few seconds", chest > 4 && chest < 8 && p.getHealth() < 18.5 && p.getHealth() > 15 && !b.part(BodyPart.CHEST).burning(), chest, p.getHealth());
        check("and leaves a burn that hurts", b.burned() && b.painFelt() > 0, b.painFelt());
        check("antiseptic cools it", take(p, Med.ANTISEPTIC) && !b.burned());
        ItemStack shirt = new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, shirt);
        b.reset();
        Injuries.acid(p, b, BodyPart.CHEST, Component.literal("test"));
        ticks(p, SurvivalConfig.ACID_SECONDS.get() * 10 + 2);
        check("armor is eaten first and halves it", shirt.getDamageValue() > 5 && !b.part(BodyPart.CHEST).burning(), shirt.getDamageValue());
        p.discard();
    }

    private void medicine() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        p.setHealth(20);
        check("a bandage has nothing to do on a healthy body", !take(p, Med.BANDAGE));
        b.bleed(BodyPart.CHEST, Body.LIGHT);
        check("a bandage stops a light bleed", take(p, Med.BANDAGE) && !b.bleeding());
        b.bleed(BodyPart.LEFT_ARM, Body.HEAVY);
        check("a tourniquet turns a heavy bleed into a light one", take(p, Med.TOURNIQUET) && b.worstBleed() == Body.LIGHT);
        b.bleed(BodyPart.LEFT_ARM, Body.HEAVY);
        b.bleed(BodyPart.HEAD, Body.LIGHT);
        check("a hemostatic dressing stops everything", take(p, Med.HEMOSTATIC_DRESSING) && !b.bleeding());
        b.breakBone(BodyPart.RIGHT_LEG);
        check("a splint mends a leg", take(p, Med.SPLINT) && !b.broken());
        b.damage(BodyPart.STOMACH, 100);
        check("a medkit does not bring back a lost part", !take(p, Med.MEDKIT) && b.lost(BodyPart.STOMACH));
        check("a surgical kit does", take(p, Med.SURGICAL_KIT) && !b.lost() && Math.abs(b.part(BodyPart.STOMACH).health() - 8.75) < 0.1, b.part(BodyPart.STOMACH).health());
        Infection.add(p, 60, 100);
        check("herbal antibiotics take off 25", take(p, Med.HERBAL_ANTIBIOTICS) && Math.abs(b.infection - 35) < 1, b.infection);
        check("and not twice in a row", !take(p, Med.HERBAL_ANTIBIOTICS));
        check("but another kind works", take(p, Med.ANTIBIOTICS) && b.infection < 1, b.infection);
        Infection.add(p, 60, 100);
        ticks(p, 5 * 1200 + 5);
        check("after the wait it can be taken again", take(p, Med.HERBAL_ANTIBIOTICS));
        p.discard();
    }

    private void hearts() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        b.reset();
        p.setHealth(10);
        b.sinceHit = 0;
        ticks(p, 190);
        check("no hearts come back right after a hit", p.getHealth() == 10, p.getHealth());
        ticks(p, 420);
        float back = p.getHealth() - 10;
        check("then they do", back > 7, back);
        p.setHealth(10);
        b.bleed(BodyPart.CHEST, Body.LIGHT);
        ticks(p, 400);
        check("not while you bleed", p.getHealth() == 10, p.getHealth());
        b.bleed(BodyPart.CHEST, Body.HEAVY);
        ticks(p, 400);
        check("a heavy bleed drains them", p.getHealth() < 7 && p.getHealth() > 4, p.getHealth());
        float chest = b.part(BodyPart.CHEST).health();
        check("and the part that bleeds", chest < 30 && chest > 28, chest);
        b.damage(BodyPart.CHEST, chest - 2);
        p.setHealth(10);
        ticks(p, 200);
        check("but never takes the part", b.part(BodyPart.CHEST).health() == 1, b.part(BodyPart.CHEST).health());
        b.reset();
        b.damage(BodyPart.CHEST, 100);
        p.setHealth(10);
        ticks(p, 400);
        check("a lost chest stops them", p.getHealth() == 10, p.getHealth());
        p.discard();
    }

    private void bars() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        b.reset();
        p.setHealth(20);
        b.infection = 80;
        ticks(p, 40);
        check("a high infection takes 4 hearts", p.getHealth() == 12, p.getHealth());
        b.reset();
        b.infection = 50;
        ticks(p, 1200);
        check("the immune system takes off half a point a minute", b.infection < 49.8 && b.infection > 48.7, b.infection);
        b.stress = 60;
        b.sinceFight = 100000;
        Stress.relax(p, 1300);
        ticks(p, 1200);
        check("Relaxed lowers stress by about 24 a minute", b.stress < 40 && b.stress > 30, b.stress);
        p.removeEffect(AlekseysSurvival.RELAXED);
        smoke(p, "cigarette", SurvivalConfig.NICOTINE_LIMIT.get());
        check("a few cigarettes are fine, and add up", !p.hasEffect(AlekseysSurvival.NICOTINE_SICK) && p.getEffect(AlekseysSurvival.RELAXED).getDuration() == 600 * SurvivalConfig.NICOTINE_LIMIT.get());
        smoke(p, "cigarette", 1);
        check("one more makes you sick", p.hasEffect(AlekseysSurvival.NICOTINE_SICK));
        b.stress = 0;
        float immune = Infection.immuneShare(p, b);
        smoke(p, "vodka", SurvivalConfig.ALCOHOL_LIMIT.get() + 1);
        check("too much vodka makes you drunk and halves the immune system", p.hasEffect(AlekseysSurvival.DRUNK) && immune == 1 && Infection.immuneShare(p, b) == 0.5f, immune);
        p.removeAllEffects();
        check("staying up late raises stress", Stress.nightGain(18000, 30, false) >= 5, Stress.nightGain(18000, 30, false));
        check("not by day, asleep or past the cap", Stress.nightGain(6000, 30, false) + Stress.nightGain(18000, 30, true) + Stress.nightGain(18000, 100, false) == 0);
        b.stress = 90;
        p.setSprinting(true);
        ticks(p, 20 * SurvivalConfig.SPRINT_SECONDS.get() + 5);
        check("below 100 stress leaves your sprint alone", p.isSprinting());
        b.stress = 104;
        ticks(p, 20 * SurvivalConfig.SPRINT_SECONDS.get() + 5);
        check("from 100 a sprint ends", !p.isSprinting());
        b.stress = 112;
        ticks(p, 40);
        check("at 110 three hearts are gone", p.getHealth() <= 14, p.getHealth());
        b.reset();
        Infection.add(p, 100, 100);
        ticks(p, 1200 * SurvivalConfig.TURN_MINUTES.get() + 5);
        check("a full infection kills", !p.isAlive(), p.getHealth());
        check("and you rise", p.getPersistentData().getBoolean(Down.RISES));
        p.discard();
    }

    private static void smoke(ServerPlayer p, String id, int times) {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AlekseysSurvival.id(id));
        for (int i = 0; i < times; i++) new ItemStack(item).finishUsingItem(p.level(), p);
    }

    private void ground(LivingEntity zombie) {
        ServerPlayer p = player();
        Body b = Body.of(p);
        hit(p, zombie, 100);
        check("at 0 hearts you go down instead of dying", p.isAlive() && b.down(), p.getHealth(), b.down);
        ticks(p, 5);
        hit(p, zombie, 100);
        check("the first second on the ground is safe", p.isAlive());
        check("a combat stim gets you up", take(p, Med.COMBAT_STIM) && !b.down() && p.isAlive());
        p.setHealth(1);
        hit(p, zombie, 100);
        ticks(p, 20 * SurvivalConfig.DOWN_SECONDS.get() + 2);
        check("alone you get up by yourself", p.isAlive() && !b.down() && p.getHealth() == SurvivalConfig.UP_HP.get().floatValue(), p.getHealth(), b.down);
        hit(p, zombie, 100);
        ticks(p, 20 * SurvivalConfig.DOWN_SECONDS.get() + 2);
        check("but not twice", !p.isAlive());
        p.discard();
        p = player();
        hit(p, zombie, 100);
        ticks(p, 30);
        hit(p, zombie, 100);
        check("zombies can finish you", !p.isAlive() && p.getPersistentData().getBoolean(Down.RISES));
        p.discard();
        p = player();
        p.kill();
        check("/kill still kills", !p.isAlive());
        p.discard();
    }

    private void passingOut() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        Vec3 before = p.position();
        b.stress = 119.99f;
        Stress.add(p, 5);
        ticks(p, 2);
        check("at 120 you pass out", b.passingOut > 0, b.stress, b.passingOut);
        ticks(p, 101);
        check("you wake up with stress 100 and half your hearts", b.passingOut == 0 && Math.abs(b.stress - 100) < 1 && p.getHealth() == 10, b.stress, p.getHealth());
        int horde = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24),
                e -> e.getType().is(Hits.INFECTS) || e.getType().is(Hits.INFECTS_A_LITTLE)).size();
        boolean hooked = net.neoforged.fml.ModList.get().isLoaded("alekseyshordes");
        check("beside a horde", !hooked || horde >= 4 && p.position().distanceTo(before) > 1, horde, p.position());
        p.discard();
    }

    private <T extends net.minecraft.world.entity.Entity> List<T> near(Class<T> type) { return level.getEntitiesOfClass(type, new AABB(at, at).inflate(12)); }

    /** Every item in there, also inside bags and pockets: "3 minecraft:dirt". */
    private static java.util.Map<String, Integer> count(Iterable<ItemStack> stacks) {
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            out.merge(s.getItem().toString(), s.getCount(), Integer::sum);
            List<ItemStack> in = new ArrayList<>(Pockets.stream(s).toList());
            dev.aleksey.survival.gear.GridContents.of(s).items().forEach(p -> in.add(p.stack()));
            count(in).forEach((k, n) -> out.merge(k, n, Integer::sum));
        }
        return out;
    }

    private static java.util.Map<String, Integer> count(Searched box) {
        List<ItemStack> all = new ArrayList<>();
        for (var part : List.of(box.pieces(), box.loose())) for (int i = 0; i < part.getContainerSize(); i++) all.add(part.getItem(i));
        return count(all);
    }

    private static java.util.Map<String, Integer> count(ServerPlayer p) {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) all.add(p.getInventory().getItem(i));
        for (Place place : Place.values()) if (place.vanilla == null) all.add(Worn.get(p, place));
        return count(all);
    }

    /** The dead leave a body with everything in it, once. */
    private void bodies() {
        near(Corpse.class).forEach(net.minecraft.world.entity.Entity::discard);
        near(ItemEntity.class).forEach(net.minecraft.world.entity.Entity::discard);
        ServerPlayer p = player();
        Mob z = EntityType.ZOMBIE.create(level);
        z.setPos(at);
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, Gear.stack("beanie"));
        z.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 2);
        level.addFreshEntity(z);
        z.hurt(p.damageSources().playerAttack(p), 1000);
        List<Corpse> bodies = near(Corpse.class);
        check("a dead zombie leaves one body and nothing on the ground", bodies.size() == 1 && near(ItemEntity.class).isEmpty(), bodies.size(), near(ItemEntity.class).size());
        if (bodies.isEmpty()) return;
        Corpse body = bodies.getFirst();
        check("with its hat on", body.pieces().getItem(Place.HEAD.ordinal()).is(Gear.stack("beanie").getItem()));
        z.tick();
        check("and is gone itself", z.isRemoved());
        body.findAll();
        CompoundTag saved = body.saveWithoutId(new CompoundTag());
        Corpse again = Things.CORPSE.get().create(level);
        again.load(saved);
        check("a body is saved with what is in it", count(again).equals(count(body)) && !count(body).isEmpty(), count(again), count(body));
        body.discard();

        ServerPlayer dead = player();
        ItemStack pack = Gear.stack("field_pack"), hoodie = Gear.stack("hoodie");
        Pickup.into(pack, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
        Worn.swap(dead, Place.BACK, pack);
        Worn.swap(dead, Place.TOP, hoodie);
        for (int i = 0; i < 36; i++) if (!OpenSlots.closed(dead, i)) dead.getInventory().items.set(i, new ItemStack(net.minecraft.world.item.Items.DIRT, i + 1));
        dead.getInventory().offhand.set(0, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        var had = count(dead);
        dead.kill();
        bodies = near(Corpse.class);
        check("a dead player leaves one body", bodies.size() == 1 && near(ItemEntity.class).isEmpty(), bodies.size(), near(ItemEntity.class).size());
        if (!bodies.isEmpty()) {
            body = bodies.getFirst();
            check("with everything they had, once", count(body).equals(had), count(body), had);
            check("that stays", body.isKept());
            // a jacket with full pockets put onto a body: the pockets lie open, and nothing is lost
            ItemStack jacket = Gear.stack("work_jacket");
            jacket.set(Gear.POCKETS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 5))));
            body.pieces().setItem(Place.TOP.ordinal(), jacket);
            check("pockets of a piece on a body lie open", count(body).getOrDefault("minecraft:gold_ingot", 0) == 5 && Pockets.stream(jacket).findAny().isEmpty(), count(body));
        }
        for (int i = 0; i < SurvivalConfig.MAX_BODIES.get() + 20; i++) {
            Mob m = EntityType.ZOMBIE.create(level);
            m.setPos(at);
            level.addFreshEntity(m);
            m.hurt(p.damageSources().playerAttack(p), 1000);
            m.tick();
        }
        check("no more bodies than allowed", near(Corpse.class).size() <= SurvivalConfig.MAX_BODIES.get(), near(Corpse.class).size());
        check("but never a player's", bodies.isEmpty() || !bodies.getFirst().isRemoved());
        near(Corpse.class).forEach(net.minecraft.world.entity.Entity::discard);
        near(ItemEntity.class).forEach(net.minecraft.world.entity.Entity::discard);
        p.discard();
    }

    /** Dropped bags, piles and explosions, on a small floor up in the air: nothing lost, nothing twice. */
    private void ground() {
        var mid = net.minecraft.core.BlockPos.containing(at.x, Math.min(at.y + 40, level.getMaxBuildHeight() - 10), at.z);
        Vec3 up = Vec3.atBottomCenterOf(mid);
        AABB all = new AABB(mid).inflate(9);
        var floor = net.minecraft.core.BlockPos.betweenClosed(mid.offset(-5, -1, -5), mid.offset(5, -1, 5));
        for (var b : floor) level.setBlock(b, net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(), 2);

        ItemStack pack = Gear.stack("daypack");
        Pickup.into(pack, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
        var had = count(List.of(pack));
        ItemEntity thrown = new ItemEntity(level, up.x, up.y, up.z, pack);
        Piles.onTick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(thrown));
        List<DroppedGear> bags = level.getEntitiesOfClass(DroppedGear.class, all);
        check("a dropped backpack lies there once, with what is in it", thrown.isRemoved() && bags.size() == 1 && count(bags.getFirst()).equals(had), bags.size());
        if (!bags.isEmpty()) {
            DroppedGear again = Things.GEAR.get().create(level);
            again.load(bags.getFirst().saveWithoutId(new CompoundTag()));
            check("and is saved like that", count(again).equals(had), count(again));
            ServerPlayer p = player();
            check("taking it puts it on, once", bags.getFirst().take(p) && bags.getFirst().isRemoved() && count(p).equals(had) && !bags.getFirst().take(p), count(p));
            p.discard();
        }

        List<ItemEntity> items = new ArrayList<>();
        for (var item : List.of(net.minecraft.world.item.Items.OAK_PLANKS, net.minecraft.world.item.Items.STICK, net.minecraft.world.item.Items.IRON_INGOT)) {
            ItemEntity e = new ItemEntity(level, up.x + items.size(), up.y, up.z, new ItemStack(item, 20), 0, 0, 0);
            e.setNoPickUpDelay();
            level.addFreshEntity(e);
            items.add(e);
        }
        // one on a hopper, one that a fan is working on
        level.setBlock(mid.offset(-3, -1, 0), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState(), 2);
        ItemEntity hopper = new ItemEntity(level, up.x - 3, up.y, up.z, new ItemStack(net.minecraft.world.item.Items.COAL), 0, 0, 0);
        ItemEntity blown = new ItemEntity(level, up.x, up.y, up.z + 2, new ItemStack(net.minecraft.world.item.Items.RAW_IRON), 0, 0, 0);
        level.addFreshEntity(hopper);
        level.addFreshEntity(blown);
        hopper.setNoPickUpDelay();
        blown.setNoPickUpDelay();
        for (int s = 0; s < 30; s++) {
            blown.getPersistentData().putInt("Time", s);
            List<ItemEntity> each = new ArrayList<>(items);
            each.add(hopper);
            each.add(blown);
            for (ItemEntity e : each) if (!e.isRemoved()) Piles.second(level, e);
            if (s == 10) check("items wait 15 seconds", items.stream().noneMatch(ItemEntity::isRemoved));
        }
        List<PileEntity> piles = piles(mid);
        check("then they are one pile", piles.size() == 1 && items.stream().allMatch(ItemEntity::isRemoved) && count(piles.getFirst()).equals(java.util.Map.of("minecraft:oak_planks", 20, "minecraft:stick", 20, "minecraft:iron_ingot", 20)),
                piles.size(), piles.isEmpty() ? "" : count(piles.getFirst()));
        check("of wood", !piles.isEmpty() && piles.getFirst().getBlockState().getValue(PileBlock.LOOK) == PileBlock.Look.WOOD);
        check("but not what machines work on", !hopper.isRemoved() && !blown.isRemoved());
        hopper.discard();
        blown.discard();
        piles.forEach(PileEntity::trash);
        check("the trash can leaves nothing", piles(mid).isEmpty() && level.getEntitiesOfClass(ItemEntity.class, all).isEmpty());

        level.setBlock(mid, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 2);
        level.setBlock(mid.east(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
        if (level.getBlockEntity(mid) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) for (int i = 0; i < 27; i++) chest.setItem(i, new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 5));
        level.explode(null, up.x, up.y + 1, up.z, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        Piles.settle(level);
        java.util.Map<String, Integer> saved = new java.util.TreeMap<>();
        piles(mid).forEach(x -> count(x).forEach((k, n) -> saved.merge(k, n, Integer::sum)));
        check("an explosion drops nothing, and a player's chest becomes a pile", level.getBlockState(mid.east()).isAir() && saved.equals(java.util.Map.of("minecraft:gold_ingot", 135)) && level.getEntitiesOfClass(ItemEntity.class, all).isEmpty(), saved);
        piles(mid).forEach(PileEntity::trash);
        for (var b : floor) level.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        level.getEntitiesOfClass(ItemEntity.class, all).forEach(net.minecraft.world.entity.Entity::discard);
    }

    private List<PileEntity> piles(net.minecraft.core.BlockPos mid) {
        List<PileEntity> out = new ArrayList<>();
        for (var b : net.minecraft.core.BlockPos.betweenClosed(mid.offset(-6, -2, -6), mid.offset(6, 3, 6))) if (level.getBlockEntity(b) instanceof PileEntity p) out.add(p);
        return out;
    }

    private void saving() {
        ServerPlayer p = player();
        Body b = Body.of(p);
        b.damage(BodyPart.HEAD, 5);
        b.bleed(BodyPart.LEFT_LEG, Body.HEAVY);
        b.stress = 42;
        b.waits.put("bandage", 77);
        b.concussion = 99;
        b.pain = 12;
        Injuries.acid(p, b, BodyPart.CHEST, Component.literal("test"));
        b.doses.put("nicotine", 2.5f);
        CompoundTag saved = p.saveWithoutId(new CompoundTag());
        ServerPlayer q = player();
        q.load(saved);
        Body c = Body.of(q);
        check("the body is saved with the player", c.serializeNBT(level.registryAccess()).equals(b.serializeNBT(level.registryAccess())));
        p.discard();
        q.discard();
    }
}
