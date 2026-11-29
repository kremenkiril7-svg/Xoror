package com.horrormod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.item.consume.UseAction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Optional;

// Огнестрел: пистолет, автомат, АК. Мгновенное попадание по лучу, патроны не нужны.
public class GunItem extends Item {
    public enum Kind {
        PISTOL(7f, 12, false, 1.7f),
        SMG(4f, 2, true, 1.9f),
        AK(6f, 3, true, 1.2f);

        final float damage;
        final int delay;
        final boolean auto;
        final float pitch;

        Kind(float damage, int delay, boolean auto, float pitch) {
            this.damage = damage;
            this.delay = delay;
            this.auto = auto;
            this.pitch = pitch;
        }
    }

    private final Kind kind;

    public GunItem(Settings settings, Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack st = user.getStackInHand(hand);
        if (kind.auto) {
            user.setCurrentHand(hand);
            return ActionResult.CONSUME;
        }
        if (user.getItemCooldownManager().isCoolingDown(st)) return ActionResult.PASS;
        if (!world.isClient) {
            shoot(world, user, kind);
            user.getItemCooldownManager().set(st, kind.delay);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.NONE;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (!kind.auto || world.isClient || !(user instanceof PlayerEntity p)) return;
        int used = getMaxUseTime(stack, user) - remainingUseTicks;
        if (used % kind.delay == 0) shoot(world, p, kind);
    }

    private static void shoot(World world, PlayerEntity p, Kind k) {
        if (!(world instanceof ServerWorld sw)) return;
        Vec3d from = p.getEyePos();
        Vec3d dir = p.getRotationVec(1.0f);
        Vec3d to = from.add(dir.multiply(60));
        BlockHitResult bhr = sw.raycast(new RaycastContext(from, to,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        if (bhr.getType() != HitResult.Type.MISS) to = bhr.getPos();

        Entity best = null;
        double bestD = Double.MAX_VALUE;
        Vec3d hit = to;
        Box box = new Box(from, to).expand(1.0);
        for (Entity e : sw.getOtherEntities(p, box, en -> en instanceof LivingEntity && en.isAlive() && !en.isSpectator())) {
            Optional<Vec3d> r = e.getBoundingBox().expand(0.3).raycast(from, to);
            if (r.isPresent()) {
                double d = from.squaredDistanceTo(r.get());
                if (d < bestD) {
                    bestD = d;
                    best = e;
                    hit = r.get();
                }
            }
        }

        double len = from.distanceTo(hit);
        for (double t = 1.5; t < len; t += 1.5) {
            Vec3d pt = from.add(dir.multiply(t));
            sw.spawnParticles(ParticleTypes.CRIT, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
        }
        sw.spawnParticles(ParticleTypes.SMOKE, hit.x, hit.y, hit.z, 4, 0.05, 0.05, 0.05, 0.01);
        sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST,
                SoundCategory.PLAYERS, 1.0f, k.pitch);

        if (best != null) {
            best.damage(sw, sw.getDamageSources().playerAttack(p), k.damage);
        }
    }
}
