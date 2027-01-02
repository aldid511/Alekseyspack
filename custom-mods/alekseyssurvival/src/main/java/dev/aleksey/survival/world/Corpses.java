package dev.aleksey.survival.world;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Who leaves a body, and how many may lie around. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Corpses {
    /** Bosses with an end of their own, splitting slimes, things that are no creature. */
    public static final TagKey<EntityType<?>> NO_BODY = TagKey.create(Registries.ENTITY_TYPE, AlekseysSurvival.id("no_body"));
    /** Killed by a machine or a mob farm: the drops fall as items, so hoppers and belts get them. */
    public static final TagKey<DamageType> FARMED = TagKey.create(Registries.DAMAGE_TYPE, AlekseysSurvival.id("farmed"));
    /** On a dead mob whose body lies there already: it goes at once instead of falling over beside it. */
    public static final String LEFT_BODY = "as_left_body";

    /** Tag of the zombie a player turned into (hordes, infection/Revenant): it has their things. */
    private static final String REVENANT = "revenant";

    private static final Map<ServerLevel, Set<Corpse>> ALL = new WeakHashMap<>();

    private Corpses() {}

    /** Last of all, when everybody has added or taken what they want. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !leavesBody(dead, event.getSource(), level)) return;
        List<ItemStack> items = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) if (!drop.getItem().isEmpty()) items.add(drop.getItem());
        if (dead instanceof Player && items.isEmpty()) return;
        Corpse body = Corpse.of(dead, items);
        if (dead.getTags().contains(REVENANT)) body.keep();
        if (!level.addFreshEntity(body)) return;
        event.getDrops().clear();
        for (ItemStack left : items) event.getDrops().add(new ItemEntity(level, dead.getX(), dead.getY() + 0.3, dead.getZ(), left));
        if (!(dead instanceof Player)) dead.getPersistentData().putBoolean(LEFT_BODY, true);
    }

    private static boolean leavesBody(LivingEntity dead, DamageSource how, ServerLevel level) {
        if (dead.getTags().contains(REVENANT)) return SurvivalConfig.BODIES.get();
        if (!SurvivalConfig.BODIES.get() || dead.getType().is(NO_BODY)) return false;
        if (dead instanceof Player p) return !(p instanceof FakePlayer) && !level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (!(dead instanceof Mob) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT) || how.is(FARMED) || how.getEntity() instanceof FakePlayer) return false;
        return dead instanceof Enemy || how.getEntity() != null;
    }

    static void added(ServerLevel level, Corpse body) {
        Set<Corpse> all = ALL.computeIfAbsent(level, l -> new LinkedHashSet<>());
        all.add(body);
        int over = all.size() - SurvivalConfig.MAX_BODIES.get();
        if (over <= 0) return;
        for (boolean done : new boolean[] {true, false}) for (Corpse c : List.copyOf(all)) {
            if (over <= 0) return;
            if (c == body || c.isRemoved() || c.isKept() || done && !c.isDone() || Searched.watched(level, c)) continue;
            c.discard();
            over--;
        }
    }

    static void removed(ServerLevel level, Corpse body) {
        Set<Corpse> all = ALL.get(level);
        if (all != null) all.remove(body);
    }
}
