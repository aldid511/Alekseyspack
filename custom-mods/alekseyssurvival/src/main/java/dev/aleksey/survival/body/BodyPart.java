package dev.aleksey.survival.body;

import dev.aleksey.survival.SurvivalConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/** The seven parts. hitShare is how often a melee hit lands there, in percent. */
public enum BodyPart {
    HEAD("head", 10, EquipmentSlot.HEAD),
    CHEST("chest", 30, EquipmentSlot.CHEST),
    STOMACH("stomach", 18, EquipmentSlot.CHEST),
    LEFT_ARM("left_arm", 14, EquipmentSlot.CHEST),
    RIGHT_ARM("right_arm", 14, EquipmentSlot.CHEST),
    LEFT_LEG("left_leg", 7, EquipmentSlot.LEGS),
    RIGHT_LEG("right_leg", 7, EquipmentSlot.LEGS);

    public final String id;
    public final int hitShare;
    /** The armor piece that covers it, until clothes come with their own places. */
    public final EquipmentSlot cover;

    BodyPart(String id, int hitShare, EquipmentSlot cover) {
        this.id = id;
        this.hitShare = hitShare;
        this.cover = cover;
    }

    public boolean arm() { return this == LEFT_ARM || this == RIGHT_ARM; }
    public boolean leg() { return this == LEFT_LEG || this == RIGHT_LEG; }
    public boolean limb() { return arm() || leg(); }
    public float max() { return SurvivalConfig.PART_HP.get(this).get().floatValue(); }
    public Component title() { return Component.translatable("alekseyssurvival.part." + id); }
}
