package dev.aleksey.hordes.blight;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.hotzone.HotZoneConfig;
import dev.aleksey.hordes.hotzone.HotZoneFight;
import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Blight samples: what the late medicines need. Two ways to get them: from the strong Blighted of a hot zone and its
 * miniboss, or grown from rotten flesh in a Mekanism pressurized reaction chamber (recipes: scripts/gen-med-recipes.py).
 * Two samples and two compost make a fertilizer that turns farmland into {@link BlightFarmland}.
 * Numbers: section "samples" of alekseyshordes-hotzones.toml.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Blight {
    public static DeferredItem<Item> SAMPLE, CULTURE;
    public static DeferredItem<BlightFertilizerItem> FERTILIZER;
    public static DeferredBlock<BlightFarmland> FARMLAND;

    private Blight() {}

    public static void init() {
        SAMPLE = ModRegistry.ITEMS.registerSimpleItem("blight_sample", new Item.Properties().rarity(Rarity.RARE));
        CULTURE = ModRegistry.ITEMS.registerSimpleItem("blight_culture", new Item.Properties().rarity(Rarity.UNCOMMON));
        FARMLAND = ModRegistry.BLOCKS.register("blight_farmland", () -> new BlightFarmland(BlockBehaviour.Properties.ofFullCopy(Blocks.FARMLAND).randomTicks()));
        FERTILIZER = ModRegistry.ITEMS.register("blight_fertilizer", () -> new BlightFertilizerItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
        ModRegistry.ITEMS.registerSimpleBlockItem("blight_farmland", FARMLAND);
    }

    public static List<Item> items() {
        return List.of(SAMPLE.get(), CULTURE.get(), FERTILIZER.get());
    }

    /** What a Blighted of a hot zone carries, by its kind. */
    public static int samples(BlightedKind kind, RandomSource rnd) {
        return switch (kind) {
            case BRUTE, SPITTER, SCREAMER -> rnd.nextInt(100) < HotZoneConfig.STRONG_SAMPLE.get() ? 1 : 0;
            case CAPTAIN -> rnd.nextInt(100) < HotZoneConfig.CAPTAIN_SAMPLE.get() ? 1 : 0;
            case JUGGERNAUT -> HotZoneConfig.JUGGERNAUT_SAMPLES.get();
            default -> 0;
        };
    }

    /** Before the body takes the drops (alekseyssurvival Corpses, lowest priority). */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Zombie z) || z.level().isClientSide) return;
        if (z.getRandom().nextInt(100) < HotZoneConfig.FLESH_CHANCE.get()) add(event, z, new ItemStack(Items.ROTTEN_FLESH));
        if (z instanceof BlightedZombie b && HotZoneFight.fromZone(b)) {
            int n = samples(b.kind(), b.getRandom());
            if (n > 0) add(event, b, new ItemStack(SAMPLE.get(), n));
        }
    }

    private static void add(LivingDropsEvent event, LivingEntity from, ItemStack stack) {
        event.getDrops().add(new ItemEntity(from.level(), from.getX(), from.getY(), from.getZ(), stack));
    }

    /** The miniboss's own reward, handed to each player who was there. */
    public static void reward(ServerPlayer p) {
        int n = HotZoneConfig.BOSS_SAMPLES.get();
        if (n <= 0) return;
        ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(SAMPLE.get(), n));
        p.sendSystemMessage(Component.translatable("message.alekseyshordes.blight.reward", n));
    }
}
