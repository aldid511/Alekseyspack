package dev.aleksey.hordes.infection;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * A player killed by a Blighted zombie, or by the infection, rises as a Revenant that carries everything they had (inventory, armor,
 * offhand). Kill it and the items drop. It never despawns while it holds them. Items live in the entity's
 * persistent data ("revenant_items").
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Revenant {
    public static final String TAG = "revenant";
    private static final String ITEMS = "revenant_items";
    private static final ResourceLocation TOUGH = AlekseysHordes.id("revenant_hp");

    private Revenant() {}

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level
                && !dev.aleksey.hordes.hotzone.arena.Arenas.inside(player) // what you lose there is lost
                && (event.getSource().getEntity() instanceof BlightedZombie
                    || player.getPersistentData().getBoolean(dev.aleksey.survival.body.Down.RISES))) {
            ListTag items = new ListTag();
            for (ItemEntity ie : event.getDrops()) {
                ItemStack s = ie.getItem();
                if (!s.isEmpty()) items.add(s.save(player.registryAccess()));
            }
            event.setCanceled(true);
            rise(level, player, items);
        } else if (event.getEntity() instanceof BlightedZombie z && z.getTags().contains(TAG)
                && z.level() instanceof ServerLevel level) {
            ListTag stored = RevenantVault.get(level.getServer()).take(z.getUUID());
            if (stored == null) stored = z.getPersistentData().getList(ITEMS, Tag.TAG_COMPOUND);
            for (Tag t : stored) {
                ItemStack.parse(level.registryAccess(), (CompoundTag) t)
                        .ifPresent(s -> event.getDrops().add(new ItemEntity(level, z.getX(), z.getY() + 0.3, z.getZ(), s)));
            }
        }
    }

    private static void rise(ServerLevel level, ServerPlayer player, ListTag items) {
        BlightedZombie z = ModEntities.BLIGHTED_WALKER.get().create(level);
        if (z == null) return;
        z.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0f);
        z.finalizeSpawn(level, level.getCurrentDifficultyAt(player.blockPosition()), MobSpawnType.EVENT, null);
        z.setPersistenceRequired();
        z.addTag(TAG);
        z.setGlowingTag(true);
        z.setCustomName(Component.literal("Revenant of " + player.getGameProfile().getName()).withStyle(ChatFormatting.DARK_RED));
        z.setCustomNameVisible(true);
        var hp = z.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.addPermanentModifier(new AttributeModifier(TOUGH, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        z.setHealth(z.getMaxHealth());
        ListTag kept = new ListTag();
        for (Tag t : items) {
            ItemStack s = ItemStack.parse(level.registryAccess(), (CompoundTag) t).orElse(ItemStack.EMPTY);
            if (dev.aleksey.hordes.gear.MilitaryGear.is(s)) {
                EquipmentSlot slot = s.getEquipmentSlot(); // null: gloves and tops, which a zombie has no slot for
                if (slot != null && z.getItemBySlot(slot).isEmpty()) {
                    z.setItemSlot(slot, s);
                    z.setDropChance(slot, 1.0F);
                    continue;
                }
            }
            kept.add(t);
        }
        items = kept;
        z.getPersistentData().put(ITEMS, items);
        RevenantVault.get(level.getServer()).put(z.getUUID(), items);
        level.addFreshEntity(z);
        player.sendSystemMessage(Component.literal("You rose as a Revenant at " + player.blockPosition().toShortString()
                + ". Kill it to get your items back.").withStyle(ChatFormatting.GRAY));
    }
}
