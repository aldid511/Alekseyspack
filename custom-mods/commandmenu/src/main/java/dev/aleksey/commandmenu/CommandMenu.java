package dev.aleksey.commandmenu;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Opens with F6, the /menu command or the button on the title screen. Client only. */
@Mod(value = "commandmenu", dist = Dist.CLIENT)
public final class CommandMenu {
    private static final KeyMapping OPEN = new KeyMapping("key.commandmenu.open", GLFW.GLFW_KEY_F6, "key.categories.commandmenu");

    public CommandMenu(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::titleButton);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN.consumeClick()) if (mc.screen == null) mc.setScreen(new MenuScreen(""));
        Runner.tick(mc);
    }

    private void titleButton(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen)) return;
        event.addListener(Button.builder(Component.literal("Command Menu"), b -> Minecraft.getInstance().setScreen(new MenuScreen("")))
                .bounds(6, 6, 90, 20).build());
    }

    /** /menu, /menu some words (search), /menu code [value ...] (run it, values fill its blanks in order). */
    private void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("menu")
                .executes(c -> open(""))
                .then(Commands.argument("what", StringArgumentType.greedyString())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Library.load().entries().stream().map(Library.Entry::code), b))
                        .executes(this::byCode)));
    }

    private int byCode(CommandContext<CommandSourceStack> context) {
        String text = StringArgumentType.getString(context, "what").trim();
        String[] words = text.split("\\s+");
        Library.Entry entry = Library.load().find(words[0]);
        if (entry == null) return open(text);
        List<Library.Blank> blanks = entry.blanks();
        List<String> values = new ArrayList<>();
        for (int i = 1; i < words.length && values.size() < blanks.size(); i++) values.add(words[i]);
        boolean filled = !blanks.isEmpty() && values.size() == blanks.size();
        Minecraft mc = Minecraft.getInstance();
        // queued: the chat screen closes itself after this returns and would close ours with it
        boolean empty = values.size() < blanks.size() && blanks.subList(values.size(), blanks.size()).stream().anyMatch(b -> b.first().isBlank());
        if (empty || entry.needsDetail() && !(filled && entry.world() == null && !entry.confirm())) {
            mc.tell(() -> mc.setScreen(new DetailScreen(entry, null)));
        } else {
            for (Library.Blank blank : blanks) if (values.size() < blanks.size()) values.add(blank.first());
            mc.tell(() -> Runner.run(entry, values));
        }
        return 1;
    }

    private static int open(String search) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> mc.setScreen(new MenuScreen(search)));
        return 1;
    }
}
