package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.defense.DefenseBlock;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.infection.Infection;
import dev.aleksey.hordes.med.TriageBody;
import dev.aleksey.hordes.stress.Stress;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * For the test areas: /hordetest ailment &lt;kind&gt; gives the player one ailment (or heals everything), and
 * /hordetest lure &lt;pos&gt; makes the refractory there a zombie target.
 */
public final class TestCommand {
    private static final List<String> KINDS = List.of("light_bleed", "heavy_bleed", "fracture", "blacked",
            "infected_wound", "infection", "pain", "blood_loss", "stress", "damage", "heal");

    private TestCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordetest").requires(s -> s.hasPermission(2))
                .then(Commands.literal("ailment").then(Commands.argument("kind", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(KINDS, b))
                        .executes(c -> ailment(c.getSource(), StringArgumentType.getString(c, "kind")))))
                .then(Commands.literal("lure").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> lure(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"))))));
    }

    /** A block set by a function is not registered as anyone's base, so zombies ignore it. This makes them want it. */
    private static int lure(CommandSourceStack src, BlockPos pos) {
        if (!(src.getLevel().getBlockState(pos).getBlock() instanceof DefenseBlock block)) {
            src.sendFailure(Component.literal("There is no Home Block or refractory there."));
            return 0;
        }
        DefenseRegistry.get(src.getServer()).add(src.getLevel(), pos, DefenseRegistry.TEST_OWNER, block.kind());
        return 1;
    }

    private static int ailment(CommandSourceStack src, String kind) throws CommandSyntaxException {
        if (!KINDS.contains(kind)) {
            src.sendFailure(Component.literal("Unknown ailment. One of: " + String.join(", ", KINDS)));
            return 0;
        }
        ServerPlayer p = src.getPlayerOrException();
        TriageBody body = TriageBody.of(p);
        switch (kind) {
            case "infection" -> {
                Infection.cure(p);
                p.addEffect(new MobEffectInstance(ModEntities.INFECTION, dev.aleksey.hordes.WorldConfig.INFECTION_MINUTES.get() * 1200, 0));
            }
            case "stress" -> Stress.add(p, 60f);
            case "heal" -> {
                if (body != null) body.restore();
                Infection.cure(p);
                Stress.add(p, -100f);
                p.setHealth(p.getMaxHealth());
            }
            default -> {
                if (body == null) {
                    src.sendFailure(Component.literal("Triage only tracks injuries in survival: switch to survival first."));
                    return 0;
                }
                body.wound(kind);
            }
        }
        if (body != null) body.commit();
        src.sendSuccess(() -> Component.literal(kind.equals("heal") ? "Healed." : "You now have: " + kind.replace('_', ' ') + "."), false);
        return 1;
    }
}
