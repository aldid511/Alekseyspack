package dev.aleksey.hordes.field;

import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Holds medicine doses (from crates) and spends one every 2 s on each... one hurt player in range: heals 4 HP, clears poison and infection. */
public class FieldHospitalEntity extends BlockEntity {
    private static final String DOSES = "doses";
    private int doses;

    public FieldHospitalEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.FIELD_HOSPITAL_BE.get(), pos, state);
    }

    public int doses() { return doses; }

    public void addDoses(int n) { doses += n; setChanged(); }

    /** Doses stored on a medicine crate item. */
    public static int dosesOf(ItemStack crate) {
        return crate.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(DOSES);
    }

    public void serverTick(Level level) {
        if (doses <= 0 || level.getGameTime() % 40 != 0) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(8))) {
            boolean sick = p.getHealth() < p.getMaxHealth() || p.hasEffect(ModEntities.INFECTION) || p.hasEffect(MobEffects.POISON);
            if (!sick || p.isSpectator()) continue;
            p.heal(4f);
            p.removeEffect(MobEffects.POISON);
            p.removeEffect(ModEntities.INFECTION);
            doses--;
            setChanged();
            if (doses <= 0) break;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(DOSES, doses);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        doses = tag.getInt(DOSES);
    }
}
