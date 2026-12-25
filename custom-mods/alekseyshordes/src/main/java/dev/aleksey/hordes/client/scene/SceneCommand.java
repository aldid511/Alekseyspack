package dev.aleksey.hordes.client.scene;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/** /scene NAME plays one of the boss's scenes on your own screen; /scene stop ends it. Nothing in the world changes. */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class SceneCommand {
    private SceneCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("scene");
        for (Scene scene : Scene.values()) {
            root.then(Commands.literal(scene.command()).executes(c -> {
                SceneOverlay.play(scene);
                return 1;
            }));
        }
        root.then(Commands.literal("stop").executes(c -> {
            SceneOverlay.stop();
            c.getSource().sendSuccess(() -> Component.literal("Scene stopped.").withStyle(ChatFormatting.GREEN), false);
            return 1;
        }));
        event.getDispatcher().register(root);
    }
}
