package com.horrormod;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public class StatueEntity extends PathAwareEntity {
    private static final TrackedData<Integer> ANGER =
            DataTracker.registerData(StatueEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private int stage = 0;
    private boolean converted = false;

    public StatueEntity(EntityType<? extends StatueEntity> type, World world) {
        super(type, world);
        this.setAiDisabled(true);
        this.setPersistent();
    }

    public static DefaultAttributeContainer.Builder createStatueAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 20.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ANGER, 0);
    }

    public int getAnger() {
        return this.dataTracker.get(ANGER);
    }

    public void addAnger(int d) {
        this.dataTracker.set(ANGER, MathHelper.clamp(getAnger() + d, 0, 100));
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Anger", getAnger());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(ANGER, nbt.getInt("Anger"));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // Любой удар игрока: статуэтка сразу становится монстром, без таймера.
    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (source.getAttacker() instanceof PlayerEntity) {
            becomeMonster(world);
        }
        return false;
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (!this.getWorld().isClient && player instanceof ServerPlayerEntity sp) {
            if (player.isSneaking()) Dialogue.openQuestions(sp, this);
            else Dialogue.start(sp, this);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld() instanceof ServerWorld sw && !converted) {
            serverTick(sw);
        }
    }

    private void serverTick(ServerWorld sw) {
        PlayerEntity near = sw.getClosestPlayer(this, 32);
        if (near != null) {
            double dx = near.getX() - getX();
            double dz = near.getZ() - getZ();
            float yaw = (float) (MathHelper.atan2(dz, dx) * 57.29578) - 90f;
            setYaw(yaw);
            setBodyYaw(yaw);
            setHeadYaw(yaw);
        }
        if (this.age % 20 == 0) addAnger(1);

        int a = getAnger();
        int ns = a >= 90 ? 4 : a >= 75 ? 3 : a >= 55 ? 2 : a >= 30 ? 1 : 0;
        if (ns > stage) {
            stage = ns;
            onStage(sw, ns);
        }
        if (stage >= 1 && this.age % 8 == 0) footprints(sw);
        if (stage >= 2 && random.nextInt(70) == 0) claws(sw);
        if (stage >= 3 && random.nextInt(120) == 0) scream(sw);
        if (stage >= 4 && this.age % 24 == 0) {
            sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_WARDEN_HEARTBEAT,
                    SoundCategory.HOSTILE, 1.5f, 0.8f);
        }
        if (a >= 100) becomeMonster(sw);
    }

    private void tell(ServerWorld sw, String msg) {
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 1600)) {
            p.sendMessage(Text.literal(msg).formatted(Formatting.DARK_RED, Formatting.ITALIC), false);
        }
    }

    private void onStage(ServerWorld sw, int s) {
        switch (s) {
            case 1 -> tell(sw, "Ты слышишь шаги?..");
            case 2 -> tell(sw, "Что-то скребёт по земле. Когти.");
            case 3 -> tell(sw, "Она кричит. Не оборачивайся.");
            case 4 -> tell(sw, "Она трескается. Беги.");
        }
    }

    private void footprints(ServerWorld sw) {
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 900)) {
            double ang = random.nextDouble() * Math.PI * 2;
            double r = 3 + random.nextDouble() * 4;
            double x = p.getX() + Math.cos(ang) * r;
            double z = p.getZ() + Math.sin(ang) * r;
            sw.spawnParticles(ParticleTypes.LARGE_SMOKE, x, p.getY() + 0.05, z, 1, 0.1, 0, 0.1, 0.0);
            if (random.nextInt(4) == 0) {
                sw.playSound(null, x, p.getY(), z, SoundEvents.BLOCK_GRAVEL_STEP,
                        SoundCategory.HOSTILE, 0.9f, 0.6f);
            }
        }
    }

    private void claws(ServerWorld sw) {
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 900)) {
            sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + random.nextGaussian() * 2,
                    p.getY() + 1, p.getZ() + random.nextGaussian() * 2, 2, 0.3, 0.3, 0.3, 0);
            sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_RAVAGER_ATTACK,
                    SoundCategory.HOSTILE, 1f, 0.7f);
        }
    }

    private void scream(ServerWorld sw) {
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 900)) {
            sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_GHAST_SCREAM,
                    SoundCategory.HOSTILE, 1.2f, 0.6f);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 100, 0, false, false, false));
            p.sendMessage(Text.literal("АААААААА!").formatted(Formatting.DARK_RED, Formatting.BOLD), true);
        }
    }

    public void becomeMonster(ServerWorld sw) {
        if (converted) return;
        converted = true;
        MonsterEntity m = HorrorMod.MONSTER.create(sw, SpawnReason.EVENT);
        if (m != null) {
            m.refreshPositionAndAngles(getX(), getY(), getZ(), getYaw(), 0f);
            sw.spawnEntity(m);
        }
        LightningEntity l = EntityType.LIGHTNING_BOLT.create(sw, SpawnReason.EVENT);
        if (l != null) {
            l.setPosition(getX(), getY(), getZ());
            l.setCosmetic(true);
            sw.spawnEntity(l);
        }
        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_WARDEN_ROAR,
                SoundCategory.HOSTILE, 3f, 0.6f);
        tell(sw, "Статуэтка рассыпалась. Оно проснулось.");
        this.discard();
    }
}
