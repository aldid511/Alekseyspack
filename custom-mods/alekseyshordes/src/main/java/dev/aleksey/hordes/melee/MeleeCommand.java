package dev.aleksey.hordes.melee;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.swarm.Swarm;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /hordemelee give | table | dummies [n] | dummies off | swing item held (by the test player of /horde testplayer). Op level 2. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class MeleeCommand {
    private static final String DUMMY = "ah_melee_dummy";

    private MeleeCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hordemelee").requires(s -> s.hasPermission(2))
                .then(Commands.literal("give").executes(MeleeCommand::give))
                .then(Commands.literal("table").executes(MeleeCommand::table))
                .then(Commands.literal("dummies").executes(c -> dummies(c, 5))
                        .then(Commands.literal("off").executes(MeleeCommand::clear))
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 12)).executes(c -> dummies(c, IntegerArgumentType.getInteger(c, "n")))))
                .then(Commands.literal("swing").then(Commands.argument("item", ResourceLocationArgument.id())
                        .then(Commands.argument("held", BoolArgumentType.bool()).executes(MeleeCommand::swing)))));
    }

    private static int give(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        for (Weapon w : Weapon.values()) {
            ItemStack stack = new ItemStack(w.item());
            if (!p.getInventory().add(stack)) p.drop(stack, false);
        }
        return Weapon.values().length;
    }

    private static int table(CommandContext<CommandSourceStack> c) {
        for (Weapon w : Weapon.values()) {
            var f = w.family.get();
            c.getSource().sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "%s: H%d %s, %d to the head (held %.0f), %.1f swings/s, reach %.1f, stun %.1f s (held %.1f s)",
                    w.id(), w.tier, w.family.id(), w.family.damage(w.tier), w.family.damage(w.tier) * MeleeConfig.HELD_DAMAGE.get(), w.get().speed().get(),
                    f.reach().get() + w.get().reach().get(), f.stun().get() * w.get().stun().get() / 20, f.heldStun().get() * w.get().stun().get() / 20)), false);
        }
        return Weapon.values().length;
    }

    /** Zombies with 500 HP that stand still in a half circle around you, looking at you. */
    private static int dummies(CommandContext<CommandSourceStack> c, int n) {
        var level = c.getSource().getLevel();
        Vec3 at = c.getSource().getPosition();
        float yaw = c.getSource().getRotation().y;
        for (int i = 0; i < n; i++) {
            float turn = yaw + (n == 1 ? 0 : -60 + 120f * i / (n - 1));
            Vec3 to = at.add(Vec3.directionFromRotation(0, turn).scale(2.2));
            Mob mob = ModEntities.REGULAR_WALKER.get().create(level);
            if (mob == null) continue;
            mob.moveTo(to.x, to.y, to.z, turn + 180, 0);
            mob.setYHeadRot(turn + 180);
            mob.setYBodyRot(turn + 180);
            mob.setNoAi(true);
            mob.addTag(DUMMY);
            level.addFreshEntity(mob);
            for (EquipmentSlot slot : EquipmentSlot.values()) mob.setItemSlot(slot, ItemStack.EMPTY);
            var health = mob.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) health.setBaseValue(500);
            mob.setHealth(mob.getMaxHealth());
        }
        return n;
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        List<Mob> all = c.getSource().getLevel().getEntitiesOfClass(Mob.class, AABB.ofSize(c.getSource().getPosition(), 128, 128, 128), m -> m.getTags().contains(DUMMY));
        all.forEach(Mob::discard);
        return all.size();
    }

    private static int swing(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = Swarm.testPlayer;
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(c, "item")));
        Family family = Melee.family(stack);
        if (p == null || family == null) {
            c.getSource().sendFailure(Component.literal(p == null ? "No test player: /horde testplayer" : "Not a melee weapon"));
            return 0;
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // it looks at the face of the nearest monster
        LivingEntity near = p.level().getNearestEntity(Mob.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().ignoreLineOfSight().ignoreInvisibilityTesting(),
                p, p.getX(), p.getY(), p.getZ(), p.getBoundingBox().inflate(8));
        if (near != null) {
            Vec3 to = near.getEyePosition().subtract(p.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            p.setYRot(yaw);
            p.setYHeadRot(yaw);
            p.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
        }
        var hits = Swings.land(p, stack, family, BoolArgumentType.getBool(c, "held"));
        c.getSource().sendSuccess(() -> Component.literal("Swing hit " + hits.size() + ": " + hits.stream()
                .map(h -> String.format(java.util.Locale.ROOT, "%.1f -> %.1f stun %d", h.before(), h.after(), h.stun())).collect(Collectors.joining("; "))), false);
        return hits.size();
    }
}
