package com.horrormod;

import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

public class MonsterEntity extends PathAwareEntity {
    public static final int LIFE_TICKS = 3 * 60 * 20; // 3 минуты

    private int life = LIFE_TICKS;
    private UUID owner;
    private boolean done = false;

    public MonsterEntity(EntityType<? extends MonsterEntity> type, World world) {
        super(type, world);
        this.setPersistent();
        this.setInvulnerable(true); // убить нельзя
    }

    public static DefaultAttributeContainer.Builder createMonsterAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 1000.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.45)
                .add(EntityAttributes.ATTACK_DAMAGE, 14.0)
                .add(EntityAttributes.ATTACK_KNOCKBACK, 2.0)
                .add(EntityAttributes.FOLLOW_RANGE, 90.0)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    public void setOwner(UUID u) {
        this.owner = u;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Life", life);
        if (owner != null) nbt.putString("Owner", owner.toString());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Life")) life = nbt.getInt("Life");
        String o = nbt.getString("Owner");
        if (!o.isEmpty()) {
            try {
                owner = UUID.fromString(o);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(1, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 1.0));
        this.goalSelector.add(6, new LookAroundGoal(this));
        this.targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    // Убить нельзя, но оружие его на секунду замедляет.
    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (source.getAttacker() instanceof PlayerEntity) {
            this.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 3));
            world.spawnParticles(ParticleTypes.CRIT, getX(), getY() + 1.5, getZ(), 6, 0.5, 0.5, 0.5, 0.1);
        }
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (this.getWorld().isClient || !(player instanceof ServerPlayerEntity sp)) return ActionResult.SUCCESS;
        ItemStack st = player.getStackInHand(hand);
        if (st.isOf(HorrorMod.MEDKIT) && this.getWorld() instanceof ServerWorld sw) {
            if (!player.isCreative()) st.decrement(1);
            calmDown(sw, sp);
            return ActionResult.SUCCESS;
        }
        if (player.isSneaking()) Dialogue.showQuestions(sp);
        return ActionResult.SUCCESS;
    }

    // Монстр успокаивается и снова становится статуэткой в руках.
    public void calmDown(ServerWorld sw, ServerPlayerEntity giver) {
        if (done) return;
        done = true;
        ItemStack stack = new ItemStack(HorrorMod.STATUE_ITEM);
        ServerPlayerEntity target = giver;
        if (target == null && owner != null) {
            PlayerEntity o = sw.getPlayerByUuid(owner);
            if (o instanceof ServerPlayerEntity so) target = so;
        }
        if (target == null) {
            ServerPlayerEntity np = null;
            double best = 100 * 100;
            for (ServerPlayerEntity p : sw.getPlayers()) {
                double d = p.squaredDistanceTo(this);
                if (d < best) {
                    best = d;
                    np = p;
                }
            }
            target = np;
        }
        if (target != null) HorrorMod.giveInHand(target, stack);
        else sw.spawnEntity(new ItemEntity(sw, getX(), getY() + 0.5, getZ(), stack));

        sw.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.5, getZ(), 20, 1.0, 1.0, 1.0, 0.0);
        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ALLAY_AMBIENT_WITH_ITEM,
                SoundCategory.NEUTRAL, 2f, 0.7f);
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 2500)) {
            p.sendMessage(Text.literal("Оно успокоилось и снова стало статуэткой. Она у тебя в руках.")
                    .formatted(Formatting.GREEN, Formatting.ITALIC), false);
        }
        this.discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (done || !(this.getWorld() instanceof ServerWorld sw)) return;

        life--;
        if (life == 1200) tellAll(sw, "Оно слабеет... Ещё минута.");
        if (life == 200) tellAll(sw, "Оно засыпает...");
        if (life <= 0) {
            calmDown(sw, null);
            return;
        }

        // Если хозяин ушёл дальше 50 блоков, монстр телепортируется к нему.
        if (this.age % 20 == 0 && owner != null) {
            PlayerEntity o = sw.getPlayerByUuid(owner);
            if (o != null && this.squaredDistanceTo(o) > 50 * 50) {
                HorrorMod.teleportNear(sw, this, o);
                sw.playSound(null, o.getX(), o.getY(), o.getZ(), SoundEvents.ENTITY_ENDERMAN_STARE,
                        SoundCategory.HOSTILE, 1.5f, 0.5f);
            }
        }

        if (this.age % 4 == 0) breakBlocks(sw);
        if (this.age % 6 == 0) {
            sw.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 6, 1.2, 1.0, 1.2, 0.02);
            sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.5, getZ(), 2, 0.8, 0.3, 0.8, 0.01);
        }
        if (random.nextInt(200) == 0) {
            sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_WARDEN_ROAR,
                    SoundCategory.HOSTILE, 3.5f, 0.5f);
        }
        if (random.nextInt(500) == 0) {
            LightningEntity l = EntityType.LIGHTNING_BOLT.create(sw, SpawnReason.EVENT);
            if (l != null) {
                l.setPosition(getX() + random.nextGaussian() * 6, getY(), getZ() + random.nextGaussian() * 6);
                l.setCosmetic(true);
                sw.spawnEntity(l);
            }
        }
        if (this.age % 80 == 0) {
            for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 900)) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 140, 0, false, false, false));
                if (p.squaredDistanceTo(this) < 144) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0, false, false, false));
                }
                sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WARDEN_HEARTBEAT,
                        SoundCategory.HOSTILE, 1.8f, 0.6f);
            }
        }
    }

    private void tellAll(ServerWorld sw, String msg) {
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 2500)) {
            p.sendMessage(Text.literal(msg).formatted(Formatting.DARK_RED, Formatting.ITALIC), false);
        }
    }

    // Ломает всё на пути, кроме листвы и неразрушимых блоков.
    private void breakBlocks(ServerWorld sw) {
        Vec3d f = Vec3d.fromPolar(0f, getYaw()).multiply(0.9);
        Box b = getBoundingBox().expand(0.3, 0, 0.3).offset(f.x, 0.1, f.z);
        for (BlockPos p : BlockPos.iterate(
                MathHelper.floor(b.minX), MathHelper.floor(b.minY + 0.1), MathHelper.floor(b.minZ),
                MathHelper.floor(b.maxX), MathHelper.floor(b.maxY), MathHelper.floor(b.maxZ))) {
            BlockState st = sw.getBlockState(p);
            if (st.isAir() || st.isIn(BlockTags.LEAVES)) continue;
            if (st.getBlock() instanceof FluidBlock) continue;
            if (st.getHardness(sw, p) < 0) continue;
            sw.breakBlock(p, false, this);
        }
    }
}
