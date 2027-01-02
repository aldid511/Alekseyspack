package dev.aleksey.survival.gear;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.aleksey.survival.AlekseysSurvival;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * How big and how heavy an item is. Size is in cells of our own grids; kg is for one item, or -1 for a guess by kind;
 * stack is the most of them in one place of a grid, 0 = a normal stack. The rules come from scripts/data/carry.csv, which
 * scripts/gen-carry.py turns into carry.json in the jar. config/alekseyssurvival-carry.json puts rules before them without
 * a new build, on server and clients alike: {"tacz:uzi": {"size": "3x2"}, "#c:ingots": {"kg": 0.2}}
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public record Carry(int width, int height, float kg, int stack) {
    /** One line of the table; a column it says nothing about is 0, or -1 for kg. */
    private record Rule(BiPredicate<ItemStack, String> fits, int width, int height, float kg, int stack) {}

    private static final String FILE = "/data/alekseyssurvival/carry.json", CONFIG = "alekseyssurvival-carry.json";
    /** A full stack of blocks, a full stack of anything else, and something that doesn't stack. */
    private static final float BLOCKS = 6, STACK = 3, SINGLE = 1.5f;
    private static final int BIGGEST = 9;
    /** TaCZ has one item for all guns, one for all rounds and one for all attachments; these say which it is. */
    private static final String[] TACZ = {"GunId", "AmmoId", "AttachmentId"};

    private static final List<Rule> RULES = new ArrayList<>();
    /** Found before, by item or TaCZ id. Tags can change what fits, so they empty it. */
    private static final Map<Object, Carry> KNOWN = new ConcurrentHashMap<>();

    public static Carry of(ItemStack stack) {
        String tacz = tacz(stack);
        Object key = tacz == null ? stack.getItem() : tacz;
        Carry known = KNOWN.get(key);
        if (known == null) KNOWN.put(key, known = find(stack, tacz));
        return known;
    }

    private static String tacz(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("tacz")) return null;
        CompoundTag tag = data.getUnsafe(); // only read, and often: no copy
        for (String key : TACZ) if (tag.contains(key)) return tag.getString(key);
        return null;
    }

    private static Carry find(ItemStack stack, String tacz) {
        int width = 0, height = 0, most = 0;
        float kg = -1;
        // what the table says about the gun itself comes before what it says about all guns
        for (String id : tacz == null ? new String[] {null} : new String[] {tacz, null}) {
            for (Rule r : RULES) {
                if (!r.fits.test(stack, id)) continue;
                if (width == 0 && r.width > 0) {
                    width = r.width;
                    height = r.height;
                }
                if (kg < 0) kg = r.kg;
                if (most == 0) most = r.stack;
            }
        }
        return new Carry(Math.max(1, width), Math.max(1, height), kg, most);
    }

    /** The most of this in one place of a grid. */
    public static int most(ItemStack stack) {
        int most = of(stack).stack;
        return most > 0 ? Math.min(most, stack.getMaxStackSize()) : stack.getMaxStackSize();
    }

    /** One of them, without what is inside it. */
    public static float one(ItemStack stack) {
        float one = stack.getItem() instanceof WearItem w ? w.wear.kg : stack.getItem() instanceof PlateItem p ? p.wear.kg : of(stack).kg;
        if (one >= 0) return one;
        return stack.getMaxStackSize() == 1 ? SINGLE : (stack.getItem() instanceof BlockItem ? BLOCKS : STACK) / stack.getMaxStackSize();
    }

    /** The whole stack, with everything inside it. */
    public static float kg(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        float in = GridContents.of(stack).kg() + (PlateItem.holder(stack) ? kg(PlateItem.in(stack)) : 0);
        for (ItemStack s : stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems()) in += kg(s); // a bandoleer
        return one(stack) * stack.getCount() + in;
    }

    @SubscribeEvent
    public static void tagsChanged(TagsUpdatedEvent event) { KNOWN.clear(); }

    static {
        config();
        try (InputStream in = Carry.class.getResourceAsStream(FILE)) {
            add(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + FILE, e);
        }
    }

    /** The pack's own rules first. A broken file is reported; what came before the mistake counts. */
    private static void config() {
        Path file = FMLPaths.CONFIGDIR.get().resolve(CONFIG);
        if (!Files.exists(file)) return;
        try (Reader in = Files.newBufferedReader(file)) {
            add(JsonParser.parseReader(in).getAsJsonObject());
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("{} is not used from the mistake on: {}", CONFIG, e.toString());
        }
    }

    private static void add(JsonObject rows) {
        for (var row : rows.entrySet()) {
            JsonObject o = row.getValue().getAsJsonObject();
            String[] size = o.has("size") ? o.get("size").getAsString().split("x") : new String[] {"0", "0"};
            int width = Integer.parseInt(size[0].trim()), height = Integer.parseInt(size[1].trim());
            if (o.has("size") && (width < 1 || height < 1 || width > BIGGEST || height > BIGGEST)) throw new IllegalArgumentException(row.getKey() + ": size " + o.get("size"));
            RULES.add(new Rule(fits(row.getKey()), width, height, o.has("kg") ? o.get("kg").getAsFloat() : -1, o.has("stack") ? o.get("stack").getAsInt() : 0));
        }
    }

    /** id = the TaCZ id to test, or null for the item itself. */
    private static BiPredicate<ItemStack, String> fits(String name) {
        if (name.startsWith("#")) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1)));
            return (stack, id) -> id == null && stack.is(tag);
        }
        if (!name.contains("*")) return (stack, id) -> name.equals(id == null ? id(stack) : id);
        Pattern pattern = Pattern.compile("\\Q" + name.replace("*", "\\E.*\\Q") + "\\E");
        return (stack, id) -> pattern.matcher(id == null ? id(stack) : id).matches();
    }

    private static String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
}
