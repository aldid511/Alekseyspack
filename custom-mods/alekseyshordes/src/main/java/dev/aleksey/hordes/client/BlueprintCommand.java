package dev.aleksey.hordes.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.aleksey.hordes.AlekseysHordes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Share codes for Create schematics (files in the instance's schematics folder, so they follow you to every world).
 * /blueprint export NAME copies NAME.nbt to the clipboard as text. /blueprint import NAME saves the code in the
 * clipboard as NAME.nbt (codes are far too long to type into chat). Client side only.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class BlueprintCommand {
    private static final String PREFIX = "AHBP1:";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final int MAX_CODE = 8_000_000;
    private static final long MAX_NBT = 64L * 1024 * 1024;

    private BlueprintCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("blueprint")
                .then(Commands.literal("export").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
                        .executes(c -> exportCode(c.getSource(), StringArgumentType.getString(c, "name")))))
                .then(Commands.literal("import").then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> importCode(c.getSource(), StringArgumentType.getString(c, "name"))))));
    }

    private static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("schematics"); }

    private static Stream<String> names() {
        try (Stream<Path> files = Files.list(folder())) {
            return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".nbt"))
                    .map(f -> f.substring(0, f.length() - 4)).filter(f -> NAME.matcher(f).matches()).toList().stream();
        } catch (IOException e) {
            return Stream.empty();
        }
    }

    private static int exportCode(CommandSourceStack src, String name) {
        Path file = folder().resolve(name + ".nbt");
        if (!NAME.matcher(name).matches() || !Files.isRegularFile(file)) return fail(src, "No schematic called " + name + ".");
        try {
            String code = PREFIX + Base64.getEncoder().encodeToString(Files.readAllBytes(file));
            if (code.length() > MAX_CODE) return fail(src, "This schematic is too big for a code. Send the file itself.");
            Minecraft.getInstance().keyboardHandler.setClipboard(code);
            return done(src, "Copied the code for " + name + " (" + code.length() + " characters). Paste it anywhere to share it.");
        } catch (IOException e) {
            return fail(src, "Could not read the file: " + e.getMessage());
        }
    }

    private static int importCode(CommandSourceStack src, String name) {
        if (!NAME.matcher(name).matches()) return fail(src, "Use only letters, numbers, - and _ in the name.");
        String code = Minecraft.getInstance().keyboardHandler.getClipboard().strip();
        if (!code.startsWith(PREFIX) || code.length() > MAX_CODE) return fail(src, "Copy a blueprint code first, then run this again.");
        Path file = folder().resolve(name + ".nbt");
        if (Files.exists(file)) return fail(src, "You already have a schematic called " + name + ". Pick another name.");
        try {
            byte[] data = Base64.getDecoder().decode(code.substring(PREFIX.length()));
            CompoundTag nbt = NbtIo.readCompressed(new java.io.ByteArrayInputStream(data), NbtAccounter.create(MAX_NBT));
            if (!nbt.contains("blocks", Tag.TAG_LIST) || !nbt.contains("size", Tag.TAG_LIST)) return fail(src, "That code is not a schematic.");
            Files.createDirectories(folder());
            Files.write(file, data);
            return done(src, "Saved as " + name + ". Load it in a Schematic Table.");
        } catch (IllegalArgumentException | IOException | net.minecraft.nbt.NbtAccounterException e) {
            return fail(src, "That code is damaged. Copy all of it and try again.");
        }
    }

    private static int done(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int fail(CommandSourceStack src, String text) {
        src.sendFailure(Component.literal(text));
        return 0;
    }
}
