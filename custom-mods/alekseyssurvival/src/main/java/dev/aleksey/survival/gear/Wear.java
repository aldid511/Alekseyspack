package dev.aleksey.survival.gear;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.aleksey.survival.body.BodyPart;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Every piece of clothing and armor, every backpack and every armor plate. The rows come from scripts/data/gear.csv, which
 * scripts/gen-clothes.py turns into gear.json in the jar, with icon, skin and name: a new piece needs no Java.
 * config/alekseyssurvival-gear.json changes single numbers without a new build, on server and clients alike:
 * {"hoodie": {"slots": 5}, "riot_suit": {"melee": 60, "speed": -10}}
 */
public final class Wear {
    /** A backpack's box on the back, in skin pixels: how far below the shoulders it starts, and whether a rolled mat lies on top. */
    public record Shape(int w, int h, int d, int top, boolean roll) {}

    private static final String FILE = "/data/alekseyssurvival/gear.json", CONFIG = "alekseyssurvival-gear.json";
    private static final Map<String, Wear> ALL = new LinkedHashMap<>();

    public final String id;
    /** Null for an armor plate, which goes into a carrier. */
    public final @Nullable Place place;
    /** melee, shot: percent of the damage it stops; wounds: of bleeds and infections; lasts: hits. */
    public final int tier, slots, gridWidth, gridHeight, rifles, melee, shot, wounds, lasts, search, speed;
    /** Cloth strips it rips into; 0 = it does not rip. */
    public final int strips;
    /** Police and army gear; it replaced the military sets. */
    public final boolean armor;
    public final boolean holdsPlate;
    public final float kg;
    public final Set<BodyPart> covers;
    public final @Nullable Shape shape;

    private Wear(String id, JsonObject o) {
        this.id = id;
        String at = o.get("place").getAsString();
        place = at.equals("plate") ? null : Place.valueOf(at.toUpperCase(java.util.Locale.ROOT));
        tier = number(o, "tier");
        slots = Math.min(9, number(o, "slots"));
        gridWidth = Math.min(9, number(o, "width"));
        gridHeight = number(o, "height");
        rifles = number(o, "rifles");
        melee = number(o, "melee");
        shot = number(o, "shot");
        wounds = number(o, "wounds");
        lasts = number(o, "lasts");
        search = number(o, "search");
        speed = number(o, "speed");
        strips = number(o, "strips");
        armor = number(o, "armor") > 0;
        holdsPlate = number(o, "plate") > 0;
        kg = o.get("kg").getAsFloat();
        covers = o.has("covers") ? parts(o.get("covers").getAsString()) : usual(place);
        shape = o.has("shape") ? new Gson().fromJson(o.get("shape"), Shape.class) : null;
    }

    private static int number(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsInt() : 0; }

    private static Set<BodyPart> parts(String names) {
        Set<BodyPart> out = EnumSet.noneOf(BodyPart.class);
        for (BodyPart part : BodyPart.values()) for (String name : names.split(" "))
            if (part.id.equals(name) || part.arm() && name.equals("arms") || part.leg() && name.equals("legs")) out.add(part);
        return out;
    }

    private static Set<BodyPart> usual(@Nullable Place place) {
        if (place == null) return parts("chest stomach");
        return parts(switch (place) {
            case HEAD -> "head";
            case TOP -> "chest stomach arms";
            case BODY -> "chest stomach";
            case PANTS, SHOES -> "legs";
            case GLOVES -> "arms";
            case BACK -> "";
        });
    }

    public boolean coversArms() { return covers.contains(BodyPart.LEFT_ARM); }
    public boolean coversLegs() { return covers.contains(BodyPart.LEFT_LEG); }

    public static Collection<Wear> all() { return ALL.values(); }

    public static Wear of(String id) {
        Wear w = ALL.get(id);
        if (w == null) throw new IllegalArgumentException("No such piece: " + id);
        return w;
    }

    /** The armor somebody of this tier has there: of the newest tier up to theirs, the first in the table. place null = the plate. */
    public static @Nullable Wear best(@Nullable Place place, int tier) {
        return ALL.values().stream().filter(w -> w.armor && w.place == place && w.tier <= tier)
                .reduce((a, b) -> b.tier > a.tier ? b : a).orElse(null);
    }

    /** All armor of exactly this tier. */
    public static List<Wear> armorOf(int tier) { return ALL.values().stream().filter(w -> w.armor && w.tier == tier).toList(); }

    static {
        try (InputStream in = Wear.class.getResourceAsStream(FILE)) {
            JsonObject rows = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            change(rows);
            rows.entrySet().forEach(e -> ALL.put(e.getKey(), new Wear(e.getKey(), e.getValue().getAsJsonObject())));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + FILE, e);
        }
    }

    /** The pack's own numbers over ours. A broken file is reported and ignored. */
    private static void change(JsonObject rows) {
        Path file = FMLPaths.CONFIGDIR.get().resolve(CONFIG);
        if (!Files.exists(file)) return;
        try (Reader in = Files.newBufferedReader(file)) {
            for (var piece : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
                if (!rows.has(piece.getKey())) {
                    LogUtils.getLogger().error("{}: there is no piece called {}", CONFIG, piece.getKey());
                    continue;
                }
                JsonObject row = rows.getAsJsonObject(piece.getKey());
                for (var number : piece.getValue().getAsJsonObject().entrySet()) {
                    number.getValue().getAsDouble(); // numbers only: place, parts and shape are the table's
                    row.add(number.getKey(), number.getValue());
                }
            }
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("{} is not used: {}", CONFIG, e.toString());
        }
    }
}
