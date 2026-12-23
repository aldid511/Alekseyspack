package dev.aleksey.hordes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.slf4j.Logger;

/**
 * The "doing it" animation for timed Triage medicine: in third person the arm is held up working on
 * the body (brush pose); in first person the item is brought in toward the chest and worked back
 * and forth. Also used by the pack's own meds. Registered on Triage's items from outside, through NeoForge's client item extensions.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MedicineAnimation {
    private static final Logger LOG = LogUtils.getLogger();

    private MedicineAnimation() {}

    private static final IClientItemExtensions EXTENSIONS = new IClientItemExtensions() {
        @Override
        public @Nullable HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            if (entity.isUsingItem() && entity.getUsedItemHand() == hand && entity.getUseItemRemainingTicks() > 0) {
                return HumanoidModel.ArmPose.BRUSH;
            }
            return null;
        }

        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                               float partialTick, float equipProcess, float swingProcess) {
            if (!player.isUsingItem() || player.getUseItem() != stack) return false;
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;
            float t = player.getTicksUsingItem() + partialTick;
            float rub = Mth.sin(t * 0.7F);
            // Vanilla's resting hand position, then in toward the chest and down, working back and forth.
            pose.translate(side * 0.56F, -0.52F, -0.72F);
            pose.translate(-side * 0.28F, -0.12F + 0.03F * rub, 0.18F);
            pose.mulPose(Axis.YP.rotationDegrees(side * (35F + 8F * rub)));
            pose.mulPose(Axis.XP.rotationDegrees(-20F + 6F * Mth.cos(t * 0.7F)));
            return true;
        }
    };

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            var key = BuiltInRegistries.ITEM.getKey(item);
            if (item instanceof dev.aleksey.hordes.med.MedItem
                    || key.getNamespace().equals("triage") && item.getClass().getSimpleName().equals("MedicineItem")) {
                items.add(item);
            }
        }
        for (Item item : items) {
            try {
                event.registerItem(EXTENSIONS, item);
            } catch (RuntimeException e) {
                LOG.warn("[alekseyshordes] could not add medicine animation to {}", BuiltInRegistries.ITEM.getKey(item));
            }
        }
    }
}
