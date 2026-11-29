package com.horrormod;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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

import java.util.UUID;

public class StatueEntity extends PathAwareEntity {
    private static final TrackedData<Integer> ANGER =
            DataTracker.registerData(StatueEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private static final String[] HIT_LINES = {
            "Ай", "ай", "Хватит", "ТЫ ОХРЕНЕЛ?! ХВАТИТ", "ПЕРЕСТАНЬ", "ПИПЕЦ ТЕБЕ"};

    private int stage = 0;
    private boolean converted = false;
    private int friend = 0;
    private int hits = 0;
    private int lastHitAge = -1000;
    private UUID owner;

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

    // ---------- состояние ----------
    public int getAnger() {
        return this.dataTracker.get(ANGER);
    }

    public void addAnger(int d) {
        this.dataTracker.set(ANGER, MathHelper.clamp(getAnger() + d, 0, 100));
    }

    public int getFriend() {
        return friend;
    }

    public void addFriend(int d) {
        friend = MathHelper.clamp(friend + d, 0, 100);
    }

    public boolean isKind() {
        return friend >= 100;
    }

    public boolean isConverted() {
        return converted;
    }

    // 0 спокойна, 1 встревожена, 2 в ярости, 3 добрая
    public int getMood() {
        if (isKind()) return 3;
        int a = getAnger();
        return a < 35 ? 0 : a < 70 ? 1 : 2;
    }

    public void setOwner(UUID u) {
        this.owner = u;
    }

    public void calm(int anger, int friendship) {
        addAnger(-anger);
        addFriend(friendship);
        checkKind();
    }

    private boolean wasKind = false;

    private void checkKind() {
        if (!wasKind && isKind() && this.getWorld() instanceof ServerWorld sw) {
            becomeKind(sw);
        }
    }

    public void becomeKind(ServerWorld sw) {
        wasKind = true;
        friend = 100;
        stage = 0;
        this.dataTracker.set(ANGER, 0);
        hits = 0;
        sw.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.2, getZ(), 14, 0.5, 0.6, 0.5, 0.0);
        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_VILLAGER_CELEBRATE,
                SoundCategory.NEUTRAL, 1f, 1.3f);
        for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 1600)) {
            p.sendMessage(Text.literal("Статуэтка улыбнулась. Она больше не злится.")
                    .formatted(Formatting.GREEN, Formatting.ITALIC), false);
        }
    }

    // ---------- сохранение ----------
    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Anger", getAnger());
        nbt.putInt("Friend", friend);
        nbt.putInt("Hits", hits);
        if (owner != null) nbt.putString("Owner", owner.toString());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(ANGER, nbt.getInt("Anger"));
        friend = nbt.getInt("Friend");
        hits = nbt.getInt("Hits");
        wasKind = friend >= 100;
        String o = nbt.getString("Owner");
        if (!o.isEmpty()) {
            try {
                owner = UUID.fromString(o);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ---------- удары ----------
    // 1 Ай, 2 ай, 3 Хватит, 4 ТЫ ОХРЕНЕЛ, 5 ПЕРЕСТАНЬ, 6 ПИПЕЦ ТЕБЕ: монстр.
    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (source.getAttacker() instanceof PlayerEntity pl && !converted) {
            onHit(world, pl);
        }
        return false;
    }

    private void onHit(ServerWorld sw, PlayerEntity pl) {
        if (this.age - lastHitAge < 6) return;
        lastHitAge = this.age;
        if (owner == null) owner = pl.getUuid();

        if (isKind()) {
            addFriend(-25);
            wasKind = isKind();
            pl.sendMessage(Text.literal("[Статуэтка] Ай! За что? Я же была доброй...")
                    .formatted(Formatting.GRAY), false);
            sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ALLAY_HURT, SoundCategory.NEUTRAL, 1f, 0.9f);
            return;
        }

        hits++;
        addAnger(8);
        int i = Math.min(hits, HIT_LINES.length) - 1;
        boolean last = hits >= HIT_LINES.length;
        Formatting color = i < 2 ? Formatting.GRAY : i < 4 ? Formatting.RED : Formatting.DARK_RED;
        Text line = Text.literal("[Статуэтка] " + HIT_LINES[i]).formatted(color, i >= 3 ? Formatting.BOLD : Formatting.RESET);
        for (ServerPlayerEntity p : sw.getPlayers(x -> x.squaredDistanceTo(this) < 900)) {
            p.sendMessage(line, false);
        }
        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ALLAY_HURT, SoundCategory.NEUTRAL,
                1f, 1.0f - 0.12f * i);
        if (last) becomeMonster(sw);
    }

    // ---------- взаимодействие ----------
    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (this.getWorld().isClient || !(player instanceof ServerPlayerEntity sp)) return ActionResult.SUCCESS;
        if (converted) return ActionResult.SUCCESS;

        if (player.isSneaking()) {
            pickUp(sp);
            return ActionResult.SUCCESS;
        }

        ItemStack st = player.getStackInHand(hand);
        int anger = 0, fr = 0;
        String msg = null;
        if (st.isOf(HorrorMod.MEDKIT)) {
            anger = 100;
            fr = 35;
            msg = "Лекарство... Мне стало легче. Спасибо.";
        } else if (st.isOf(HorrorMod.GINGERBREAD)) {
            anger = 15;
            fr = 10;
            msg = "Пряник! Он сладкий... Спасибо.";
        } else if (st.isOf(HorrorMod.PIE)) {
            anger = 25;
            fr = 15;
            msg = "Пирожок. Тёплый. Очень вкусно!";
        } else if (st.isOf(HorrorMod.CANDY)) {
            anger = 8;
            fr = 6;
            msg = "Конфета! Я мечтала её попробовать.";
        }
        if (msg != null) {
            if (!player.isCreative()) st.decrement(1);
            addAnger(-anger);
            addFriend(fr);
            if (this.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.2, getZ(), 6, 0.4, 0.5, 0.4, 0.0);
                sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.NEUTRAL, 1f, 1.4f);
            }
            sp.sendMessage(Text.literal("[Статуэтка] " + msg).formatted(Formatting.GREEN), false);
            checkKind();
            return ActionResult.SUCCESS;
        }

        Dialogue.open(sp, this);
        return ActionResult.SUCCESS;
    }

    private void pickUp(ServerPlayerEntity sp) {
        converted = true;
        HorrorMod.giveInHand(sp, new ItemStack(HorrorMod.STATUE_ITEM));
        if (this.getWorld() instanceof ServerWorld sw) {
            sw.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_STONE_BREAK, SoundCategory.BLOCKS, 1f, 0.8f);
        }
        Dialogue.close(sp);
        this.discard();
    }

    // ---------- жизнь ----------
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

        // Если хозяин ушёл дальше 50 блоков, статуэтка телепортируется к нему.
        if (this.age % 20 == 0 && owner != null) {
            PlayerEntity o = sw.getPlayerByUuid(owner);
            if (o != null && this.squaredDistanceTo(o) > 50 * 50) {
                HorrorMod.teleportNear(sw, this, o);
            }
        }

        if (hits > 0 && this.age - lastHitAge > 1200) {
            hits--;
            lastHitAge = this.age;
        }

        if (isKind()) {
            kindTick(sw);
            return;
        }

        if (this.age % 20 == 0) addAnger(1);

        int a = getAnger();
        int ns = a >= 90 ? 4 : a >= 75 ? 3 : a >= 55 ? 2 : a >= 30 ? 1 : 0;
        if (ns > stage) {
            stage = ns;
            onStage(sw, ns);
        } else if (ns < stage) {
            stage = ns;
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

    // Добрая статуэтка: лечит игроков рядом и иногда оставляет подарки.
    private void kindTick(ServerWorld sw) {
        if (this.age % 40 == 0) {
            for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 64)) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 0, true, false, true));
            }
            sw.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.4, getZ(), 1, 0.3, 0.2, 0.3, 0.0);
        }
        if (this.age % 3600 == 1800) {
            ItemStack gift = switch (random.nextInt(6)) {
                case 0 -> new ItemStack(Items.DIAMOND);
                case 1 -> new ItemStack(Items.EMERALD, 2);
                case 2 -> new ItemStack(Items.GOLDEN_APPLE);
                case 3 -> new ItemStack(HorrorMod.MEDKIT);
                case 4 -> new ItemStack(HorrorMod.GINGERBREAD, 2);
                default -> new ItemStack(Items.IRON_INGOT, 4);
            };
            sw.spawnEntity(new ItemEntity(sw, getX(), getY() + 0.8, getZ(), gift));
            for (ServerPlayerEntity p : sw.getPlayers(pl -> pl.squaredDistanceTo(this) < 900)) {
                p.sendMessage(Text.literal("Статуэтка оставила тебе подарок.")
                        .formatted(Formatting.GREEN, Formatting.ITALIC), false);
            }
        }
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
            default -> {}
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
            if (owner != null) m.setOwner(owner);
            sw.spawnEntity(m);
        }
        LightningEntity l = EntityType.LIGHTNING_BOLT.create(sw, SpawnReason.EVENT);
        if (l != null) {
            l.setPosition(getX(), getY(), getZ());
            l.setCosmetic(true);
            sw.spawnEntity(l);
        }
        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_WARDEN_ROAR,
                SoundCategory.HOSTILE, 3f, 0.5f);
        tell(sw, "Статуэтка рассыпалась. Оно проснулось. Оно стало больше.");
        this.discard();
    }
}
