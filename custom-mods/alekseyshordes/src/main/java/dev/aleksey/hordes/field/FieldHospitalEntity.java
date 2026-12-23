package dev.aleksey.hordes.field;

import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.infection.Infection;
import dev.aleksey.hordes.med.TriageBody;
import javax.annotation.Nullable;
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

/**
 * Holds medicine doses by kind (from {@link MedCrate}s). Every 2 s each player within 8 blocks who needs something gets
 * one dose of the kind that treats their most urgent problem.
 */
public class FieldHospitalEntity extends BlockEntity {
    private static final String LEGACY_DOSES = "doses";
    private static final String STOCK = "stock";
    private final int[] stock = new int[MedCrate.values().length];

    public FieldHospitalEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.FIELD_HOSPITAL_BE.get(), pos, state);
    }

    public int doses(MedCrate kind) { return stock[kind.ordinal()]; }

    public void addDoses(MedCrate kind, int n) {
        stock[kind.ordinal()] += n;
        setChanged();
    }

    /** The hand-packed medicine crate is a mix: half wound dressings, half antibiotics. */
    public void addMixed(int n) {
        addDoses(MedCrate.BANDAGE, n - n / 2);
        addDoses(MedCrate.ANTIBIOTIC, n / 2);
    }

    /** Doses stored on a hand-packed medicine crate item. */
    public static int dosesOf(ItemStack crate) {
        return crate.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(LEGACY_DOSES);
    }

    public void serverTick(Level level) {
        if (level.getGameTime() % 40 != 0) return;
        int total = 0;
        for (int n : stock) total += n;
        if (total == 0) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(8))) {
            if (!p.isSpectator() && p.isAlive()) treat(p);
        }
    }

    private void treat(ServerPlayer p) {
        TriageBody body = TriageBody.of(p);
        boolean sick = Infection.infected(p) || p.hasEffect(MobEffects.POISON) || body != null && body.woundInfected();
        boolean bleeding = body != null && body.worstBleed() > 0;
        boolean limbs = body != null && (body.broken() || body.blacked());
        float health = body != null ? body.ratio() : p.getHealth() / p.getMaxHealth();

        MedCrate dose;
        if (health < 0.35f && has(MedCrate.STIM)) dose = MedCrate.STIM;
        else if (bleeding) dose = pick(MedCrate.BANDAGE, MedCrate.TRAUMA);
        else if (sick) dose = pick(MedCrate.ANTIBIOTIC, null);
        else if (limbs) dose = pick(MedCrate.TRAUMA, null);
        else if (health < 0.7f) dose = pick(MedCrate.TRAUMA, MedCrate.BANDAGE);
        else if (health < 0.95f && has(MedCrate.BANDAGE)) dose = MedCrate.BANDAGE;
        else return;
        if (dose == null) return;

        addDoses(dose, -1);
        if (dose == MedCrate.ANTIBIOTIC || dose == MedCrate.FULL_CURE) {
            Infection.cure(p);
            p.removeEffect(MobEffects.POISON);
        }
        if (body == null) {
            p.heal(dose == MedCrate.BANDAGE ? 4f : 8f);
            return;
        }
        switch (dose) {
            case BANDAGE -> {
                body.stopBleeds(Integer.MAX_VALUE, 1);
                body.healWorst(8f);
            }
            case ANTIBIOTIC -> {
                body.cleanWounds();
                body.cureFever();
            }
            case TRAUMA -> {
                body.stopBleeds(Integer.MAX_VALUE, 1);
                if (body.blacked()) body.restoreBlacked(1, 0.5f);
                else body.mendBones(1);
                body.healWorst(20f);
            }
            case STIM -> {
                body.stopBleeds(Integer.MAX_VALUE, 7);
                body.healEach(0.6f);
            }
            case FULL_CURE -> {
                body.stopBleeds(Integer.MAX_VALUE, 7);
                body.cleanWounds();
                body.cureFever();
                body.restoreBlacked(7, 1f);
                body.mendBones(7);
                body.restoreBlood(1f);
                body.healEach(1f);
            }
        }
        body.commit();
    }

    private boolean has(MedCrate kind) { return stock[kind.ordinal()] > 0; }

    /** First choice, second choice, then a full cure if there is one. */
    private @Nullable MedCrate pick(MedCrate first, @Nullable MedCrate second) {
        if (has(first)) return first;
        if (second != null && has(second)) return second;
        return has(MedCrate.FULL_CURE) ? MedCrate.FULL_CURE : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag s = new CompoundTag();
        for (MedCrate c : MedCrate.values()) s.putInt(c.id, stock[c.ordinal()]);
        tag.put(STOCK, s);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag s = tag.getCompound(STOCK);
        for (MedCrate c : MedCrate.values()) stock[c.ordinal()] = s.getInt(c.id);
        int old = tag.getInt(LEGACY_DOSES); // hospitals placed before crates had kinds
        stock[MedCrate.BANDAGE.ordinal()] += old - old / 2;
        stock[MedCrate.ANTIBIOTIC.ordinal()] += old / 2;
    }
}
