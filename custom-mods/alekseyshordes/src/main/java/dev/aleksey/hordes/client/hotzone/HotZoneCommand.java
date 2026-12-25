package dev.aleksey.hordes.client.hotzone;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * /hotzone: look at each hot zone effect on its own (HotZoneFx). Runs on your own game only, works in any world.
 * sky, fog, light, colors switch on and off; ripple virus | red | shifting plays once; border puts an invisible border
 * ahead of you; cross plays the crossing where you stand; sun amber | red | violet; strength 0-100; bending on | off.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class HotZoneCommand {
    private static final double BORDER_AHEAD = 12, BORDER_RADIUS = 200, RIPPLE_AHEAD = 14;

    private HotZoneCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("hotzone");
        for (HotZoneFx.Part part : HotZoneFx.Part.values()) {
            root.then(Commands.literal(name(part)).executes(c -> {
                boolean now = !HotZoneFx.on.get(part);
                HotZoneFx.set(part, now);
                return say(c.getSource(), "Hot zone " + name(part) + (now ? " on." : " off."));
            }));
        }
        root.then(Commands.literal("all").executes(c -> {
            HotZoneFx.zone = null;
            all();
            return say(c.getSource(), "All hot zone effects on. The eclipse is in front of you.");
        }));
        root.then(Commands.literal("off").executes(c -> {
            HotZoneFx.off();
            return say(c.getSource(), "Hot zone effects off.");
        }));
        root.then(Commands.literal("border").executes(c -> {
            Vec3 at = player().position(), ahead = Vec3.directionFromRotation(0, player().getYRot());
            HotZoneFx.zone = at.add(ahead.scale(BORDER_AHEAD + BORDER_RADIUS));
            HotZoneFx.zoneRadius = BORDER_RADIUS;
            all();
            return say(c.getSource(), "An invisible border is " + (int) BORDER_AHEAD + " blocks ahead. Walk through it.");
        }));
        root.then(Commands.literal("cross").executes(c -> {
            HotZoneFx.zone = null;
            all();
            HotZoneFx.cross();
            return say(c.getSource(), "Crossing the border.");
        }));
        var ripple = Commands.literal("ripple");
        for (HotZoneFx.Ripple look : HotZoneFx.Ripple.values()) {
            ripple.then(Commands.literal(name(look)).executes(c -> {
                HotZoneFx.ripple(look, player().position().add(player().getLookAngle().multiply(1, 0, 1).normalize().scale(RIPPLE_AHEAD)).add(0, 1, 0));
                return 1;
            }));
        }
        root.then(ripple);
        var sun = Commands.literal("sun");
        for (HotZoneFx.Sun color : HotZoneFx.Sun.values()) {
            sun.then(Commands.literal(name(color)).executes(c -> {
                HotZoneFx.sun = color;
                return say(c.getSource(), "The hidden sun is " + name(color) + ".");
            }));
        }
        root.then(sun);
        root.then(Commands.literal("strength").then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(c -> {
            int percent = IntegerArgumentType.getInteger(c, "percent");
            HotZoneFx.strength = percent / 100f;
            return say(c.getSource(), "Hot zone strength " + percent + "%.");
        })));
        root.then(Commands.literal("bending")
                .then(Commands.literal("on").executes(c -> bending(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> bending(c.getSource(), false))));
        event.getDispatcher().register(root);
    }

    private static void all() {
        HotZoneFx.faceSun();
        for (HotZoneFx.Part part : HotZoneFx.Part.values()) HotZoneFx.set(part, true);
    }

    private static int bending(CommandSourceStack src, boolean on) {
        HotZoneFx.bend = on;
        return say(src, on ? "The view bends in ripples and at the border." : "The view never bends; only colors change.");
    }

    private static LocalPlayer player() { return Minecraft.getInstance().player; }

    private static String name(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    private static int say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }
}
