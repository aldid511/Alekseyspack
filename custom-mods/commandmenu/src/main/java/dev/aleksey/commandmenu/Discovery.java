package dev.aleksey.commandmenu;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.neoforged.neoforge.client.ClientCommandHandler;

/**
 * Lists every form of a mod's commands that no file describes, read from the game's own command tree, so nothing
 * is missing. Needs a world; you only see what you are allowed to use.
 */
final class Discovery {
    /** A word of a command line; a blank counts as one word even with spaces in it. */
    private static final Pattern WORD = Pattern.compile("(?:\\{[^{}]*\\}|[^\\s{}])+");

    private record Part(String text, ArgumentType<?> type) {}

    private Discovery() {}

    static void add(String tab, List<String> roots, Map<String, Library.Entry> codes, List<Library.Entry> into) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        List<List<String>> described = codes.values().stream().flatMap(e -> e.run().stream())
                .map(line -> words(line.replaceFirst("^\\s*/", ""))).toList();
        List<List<Part>> forms = new ArrayList<>();
        for (String root : roots.stream().distinct().toList()) {
            walk(mc.getConnection().getCommands().getRoot().getChild(root), new ArrayList<>(), forms);
            if (ClientCommandHandler.getDispatcher() != null)
                walk(ClientCommandHandler.getDispatcher().getRoot().getChild(root), new ArrayList<>(), forms);
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (List<Part> form : forms) {
            String run = String.join(" ", form.stream().map(Discovery::inRun).toList());
            if (!seen.add(run) || described.stream().anyMatch(line -> covers(line, form))) continue;
            String code = String.join("-", form.stream().filter(p -> p.type() == null).map(Part::text).toList())
                    .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
            if (codes.containsKey(code))
                for (Part part : form) if (part.type() != null) code += "-" + part.text().toLowerCase(java.util.Locale.ROOT);
            String unique = code;
            for (int n = 2; codes.containsKey(unique); n++) unique = code + "-" + n;
            String name = String.join(" ", form.stream().map(p -> p.type() == null ? p.text() : "<" + p.text() + ">").toList());
            Library.Entry entry = new Library.Entry(tab, "Other commands", unique, name, "Not described yet.", "",
                    List.of(run), null, "creative", false, true);
            codes.put(unique, entry);
            into.add(entry);
        }
    }

    private static <S> void walk(CommandNode<S> node, List<Part> path, List<List<Part>> forms) {
        if (node == null || path.size() > 8) return;
        path.add(new Part(node.getName(), node instanceof ArgumentCommandNode<?, ?> a ? a.getType() : null));
        if (node.getCommand() != null) forms.add(List.copyOf(path));
        for (CommandNode<S> child : node.getChildren()) walk(child, path, forms);
        path.removeLast();
    }

    private static String inRun(Part part) {
        ArgumentType<?> type = part.type();
        if (type == null) return part.text();
        String value = "";
        if (type instanceof BoolArgumentType) value = "true|false";
        else if (type instanceof EntityArgument) value = "@s";
        else if (type instanceof BlockPosArgument || type instanceof Vec3Argument) value = "~ ~ ~";
        else if (type instanceof IntegerArgumentType i && i.getMinimum() > Integer.MIN_VALUE) value = "" + i.getMinimum();
        // blank names may only hold letters and spaces
        return "{" + part.text().replaceAll("[^A-Za-z]+", " ").strip() + "=" + value + "}";
    }

    private static List<String> words(String line) {
        List<String> words = new ArrayList<>();
        Matcher m = WORD.matcher(line);
        while (m.find()) words.add(m.group());
        return words;
    }

    /** Whether a described command line is this form of the command. */
    private static boolean covers(List<String> line, List<Part> form) {
        int at = 0;
        for (Part part : form) {
            if (at >= line.size()) return false;
            String word = line.get(at);
            if (part.type() == null) {
                Matcher blank = Library.BLANK.matcher(word);
                if (!word.equals(part.text()) && !(blank.matches() && List.of(blank.group(2).split("\\|")).contains(part.text())))
                    return false;
                at++;
            } else if (part.type() instanceof StringArgumentType s && s.getType() == StringArgumentType.StringType.GREEDY_PHRASE) {
                at = line.size();
            } else if ((part.type() instanceof BlockPosArgument || part.type() instanceof Vec3Argument)
                    && !word.startsWith("{") && at + 3 <= line.size()) {
                at += 3;
            } else at++;
        }
        return at == line.size();
    }
}
