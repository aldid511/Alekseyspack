package dev.aleksey.hordes.melee;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Who a swing reaches, nearest to the crosshair first. Runs on both sides. */
public final class Reach {
    private static final TagKey<Block> SPEAR_PASSES = TagKey.create(Registries.BLOCK, AlekseysHordes.id("spear_passes"));

    private Reach() {}

    public static double blocks(Player player, ItemStack stack, Family family) {
        double own = stack.getItem() instanceof WeaponItem w ? w.weapon.get().reach().get() : 0;
        return family.get().reach().get() + own + (player.isCreative() ? 1 : 0);
    }

    /** What the weapon in hand would hit now. */
    public static List<LivingEntity> targets(Player player, ItemStack stack, Family family) {
        return targets(player, blocks(player, stack, family), family.get().arc().get(), family.get().targets().get(), family == Family.SPEAR);
    }

    /** Zombies and other monsters anywhere in the arc; anything else only right under the crosshair. */
    public static List<LivingEntity> targets(Player player, double reach, double arc, int max, boolean throughBars) {
        Vec3 eye = player.getEyePosition(), look = player.calculateViewVector(player.getXRot(), player.getYHeadRot()), end = eye.add(look.scale(reach));
        record Found(LivingEntity mob, double off) {}
        List<Found> found = new ArrayList<>();
        for (LivingEntity mob : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach + 1), e -> may(player, e))) {
            AABB box = mob.getBoundingBox();
            Vec3 near = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY), Mth.clamp(eye.z, box.minZ, box.maxZ));
            if (near.distanceToSqr(eye) > reach * reach) continue;
            boolean direct = box.inflate(mob.getPickRadius() + 0.1).contains(eye) || box.inflate(mob.getPickRadius() + 0.1).clip(eye, end).isPresent();
            double off = direct ? 0 : off(eye, look, player.getYHeadRot(), mob);
            if (!direct && (!(mob instanceof Enemy) || off > arc / 2 || !height(eye, look, box))) continue;
            if (!clear(player, eye, mob, throughBars)) continue;
            found.add(new Found(mob, off));
        }
        found.sort(Comparator.comparingDouble(Found::off).thenComparingDouble(f -> f.mob.distanceToSqr(player)));
        return found.stream().limit(max).map(Found::mob).toList();
    }

    private static boolean may(Player player, LivingEntity e) {
        if (e == player || !e.isAlive() || e.isSpectator() || !e.isAttackable() || e instanceof ArmorStand || player.isPassengerOfSameVehicle(e)) return false;
        if (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return false;
        return !(e instanceof Player other) || player.canHarmPlayer(other);
    }

    /** Degrees between the crosshair and the nearest edge of the mob, seen from above. */
    private static double off(Vec3 eye, Vec3 look, float yaw, Entity mob) {
        double dx = mob.getX() - eye.x, dz = mob.getZ() - eye.z, far = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        double to = Math.toDegrees(Math.atan2(-dx, dz));
        double half = Math.toDegrees(Math.atan2(mob.getBbWidth() / 2, far));
        return Math.max(0, Math.abs(Mth.wrapDegrees(to - yaw)) - half);
    }

    /** Swinging at the sky or at your feet hits nobody beside you. */
    private static boolean height(Vec3 eye, Vec3 look, AABB box) {
        Vec3 middle = box.getCenter();
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        if (flat < 0.17) return false;
        double far = Math.max(0, Math.sqrt((middle.x - eye.x) * (middle.x - eye.x) + (middle.z - eye.z) * (middle.z - eye.z)) - box.getXsize() / 2);
        double y = eye.y + look.y / flat * far;
        return y > box.minY - 0.5 && y < box.maxY + 0.8;
    }

    private static boolean clear(Player player, Vec3 eye, LivingEntity mob, boolean throughBars) {
        return clear(player, eye, mob.getEyePosition(), throughBars) || clear(player, eye, mob.getBoundingBox().getCenter(), throughBars);
    }

    private static boolean clear(Player player, Vec3 from, Vec3 to, boolean throughBars) {
        Level level = player.level();
        Vec3 step = to.subtract(from).normalize().scale(0.3);
        for (int i = 0; i < 4; i++) {
            var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.MISS) return true;
            if (!throughBars || !level.getBlockState(hit.getBlockPos()).is(SPEAR_PASSES)) return false;
            from = hit.getLocation().add(step);
            if (from.distanceToSqr(to) < 0.1) return true;
        }
        return false;
    }
}
