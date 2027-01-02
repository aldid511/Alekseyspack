package dev.aleksey.hordes.hotzone.arena;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.hotzone.HotZone;
import dev.aleksey.hordes.hotzone.HotZoneServerCommand;
import dev.aleksey.hordes.infection.Revenant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** The parts of /hordezone about the portal and the miniboss. They mean the closest zone; inside an arena, the one it belongs to. */
public final class ArenaCommand {
    private ArenaCommand() {}

    private interface Act { String on(ServerLevel arena, HotZone zone, CommandSourceStack from) throws com.mojang.brigadier.exceptions.CommandSyntaxException; }

    private static LiteralArgumentBuilder<CommandSourceStack> word(String word, Act act) {
        return Commands.literal(word).executes(c -> HotZoneServerCommand.run(c, (level, data, zone, x) -> {
            ServerLevel arena = level.getServer().getLevel(Arenas.ARENA);
            if (arena == null) return "This world has no arena dimension. Restart it once.";
            return act.on(arena, zone, x.getSource());
        }));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> portal() {
        return Commands.literal("portal")
                .then(word("open", (arena, zone, from) -> {
                    open(from, zone);
                    return Arenas.describe(arena, zone);
                }))
                .then(word("enter", (arena, zone, from) -> {
                    ServerPlayer p = from.getPlayerOrException();
                    if (zone.portal() == null || zone.beaten()) open(from, zone);
                    Arenas.enter(p, zone);
                    return Arenas.describe(arena, zone);
                }))
                .then(word("leave", (arena, zone, from) -> {
                    ServerPlayer p = from.getPlayerOrException();
                    if (!Arenas.inside(p)) return "You are not in an arena.";
                    Arenas.sendHome(p);
                    return "Back at the portal.";
                }))
                .then(word("exit", (arena, zone, from) -> {
                    if (zone.portal() == null) return "No portal.";
                    Vec3 at = Portals.before(from.getServer().overworld(), zone.portal());
                    return String.format(Locale.ROOT, "%d %d %d", (int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z));
                }));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> fight() {
        return Commands.literal("fight")
                .then(word("status", (arena, zone, from) -> Arenas.describe(arena, zone)))
                .then(word("start", (arena, zone, from) -> Arenas.start(arena, zone)))
                .then(word("reset", (arena, zone, from) -> Arenas.again(arena, zone)))
                .then(word("stun", (arena, zone, from) -> {
                    OutriderEntity boss = Arenas.boss(zone);
                    if (boss == null) return "No miniboss.";
                    boss.stun();
                    return Arenas.describe(arena, zone);
                }))
                .then(word("charge", (arena, zone, from) -> {
                    OutriderEntity boss = Arenas.boss(zone);
                    if (boss == null) return "No miniboss.";
                    boss.testCharge();
                    return Arenas.describe(arena, zone);
                }))
                .then(word("check", (arena, zone, from) -> check(arena, zone)));
    }

    /** Clears the zone if it still has to be, and opens the portal, also once the miniboss is dead. */
    private static void open(CommandSourceStack from, HotZone zone) {
        ServerLevel over = from.getServer().overworld();
        if (!zone.cleared()) HotZoneServerCommand.clear(over, zone);
        if (zone.portal() == null || zone.beaten()) Arenas.open(over, zone);
    }

    /** What a death in the arena leaves behind, asked with a pretend player: nothing, and no Revenant either. */
    private static String check(ServerLevel arena, HotZone zone) {
        var fake = FakePlayerFactory.getMinecraft(arena);
        Vec3 at = ArenaRoom.entrance(zone.id);
        Vec3 was = fake.position();
        fake.setPos(at);
        fake.getPersistentData().putBoolean(dev.aleksey.survival.body.Down.RISES, true);
        int before = risen(arena);
        List<ItemEntity> drops = new ArrayList<>(List.of(new ItemEntity(arena, at.x, at.y, at.z, new ItemStack(Items.DIAMOND))));
        NeoForge.EVENT_BUS.post(new LivingDropsEvent(fake, arena.damageSources().generic(), drops, true));
        fake.getPersistentData().remove(dev.aleksey.survival.body.Down.RISES);
        fake.setPos(was);
        return drops.isEmpty() && risen(arena) == before ? "A death in the arena leaves nothing." : "LEFT: " + drops + ", revenants " + (risen(arena) - before);
    }

    private static int risen(ServerLevel arena) { return arena.getEntities(ModEntities.BLIGHTED_WALKER.get(), z -> z.getTags().contains(Revenant.TAG)).size(); }
}
