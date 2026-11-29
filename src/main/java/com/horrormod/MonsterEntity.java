package com.horrormod;

import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class MonsterEntity extends PathAwareEntity {
    public MonsterEntity(EntityType<? extends MonsterEntity> type, World world) {
        super(type, world);
        this.setPersistent();
        this.setInvulnerable(true); // убить нельзя
    }

    public static DefaultAttributeContainer.Builder createMonsterAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 1000.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.42)
                .add(EntityAttributes.ATTACK_DAMAGE, 8.0)
                .add(EntityAttributes.ATTACK_KNOCKBACK, 1.5)
                .add(EntityAttributes.FOLLOW_RANGE, 80.0)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(1, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 1.0));
        this.goalSelector.add(6, new LookAroundGoal(this));
        this.targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        return false; // нельзя бить
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (!this.getWorld().isClient && player instanceof ServerPlayerEntity sp) {
            if (player.isSneaking()) Dialogue.openQuestions(sp, this);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld() instanceof ServerWorld sw) {
            if (this.age % 4 == 0) breakBlocks(sw);
            if (random.nextInt(260) == 0) {
                sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_WARDEN_ROAR,
                        SoundCategory.HOSTILE, 2.5f, 0.7f);
            }
            if (this.age % 100 == 0) {
                for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 576)) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 120, 0, false, false, false));
                    sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WARDEN_HEARTBEAT,
                            SoundCategory.HOSTILE, 1.5f, 0.7f);
                }
            }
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
