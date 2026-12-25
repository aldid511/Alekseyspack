package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.ModRegistry;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds the owner and current health of a Home Block or refractory. */
public class DefenseBlockEntity extends BlockEntity {
    @Nullable private UUID owner;
    private int health = -1; // -1 = not initialised yet, treated as full

    public DefenseBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DEFENSE_BE.get(), pos, state);
    }

    public DefenseKind kind() {
        return ((DefenseBlock) getBlockState().getBlock()).kind();
    }

    @Nullable public UUID owner() { return owner; }

    public void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public int health() { return health < 0 ? kind().maxHealth() : health; }

    public void setHealth(int health) {
        this.health = Math.max(0, Math.min(kind().maxHealth(), health));
        setChanged();
        dev.aleksey.hordes.hud.DefenseHud.onHealthChanged(getBlockPos(), this.health);
    }

    /** Repairs by up to {@code amount}. Returns the health actually restored. */
    public int repair(int amount) {
        int before = health();
        setHealth(before + amount);
        return health() - before;
    }

    /**
     * Damages the block. At zero health it is destroyed for good, which can make its owner lose.
     * Returns true if the block was destroyed.
     */
    public boolean damage(int amount) {
        if (!(level instanceof ServerLevel serverLevel) || amount <= 0) return false;
        amount = (int) Math.round(amount * dev.aleksey.hordes.director.DirectorConfig.defenseDamage());
        if (kind().isHome()) amount = dev.aleksey.hordes.story.Opening.limitDamage(serverLevel.getServer(), owner, health(), amount);
        if (amount <= 0) return false;
        setHealth(health() - amount);
        dev.aleksey.hordes.director.HordeDirector.recordDefenseDamage(serverLevel.getServer(), owner, kind(), amount);
        dev.aleksey.hordes.hud.DefenseHud.onDamaged(serverLevel, getBlockPos(), owner, kind(), health());
        if (health() > 0) return false;
        DefenseKind kind = kind();
        UUID owner = this.owner;
        BlockPos pos = getBlockPos();
        DefenseRegistry.get(serverLevel.getServer()).remove(serverLevel, pos);
        serverLevel.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(getBlockState()));
        serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        if (owner != null) DefenseRegistry.get(serverLevel.getServer()).onDestroyed(serverLevel, owner, kind, pos);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Health", health());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        health = tag.contains("Health") ? tag.getInt("Health") : -1;
    }
}
