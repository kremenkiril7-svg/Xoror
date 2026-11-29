package com.horrormod;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

// Музыкальная шкатулка: колыбельная. Успокаивает статуэтки рядом и усыпляет монстра на несколько секунд.
public class MusicBoxItem extends Item {
    public MusicBoxItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack st = user.getStackInHand(hand);
        if (user.getItemCooldownManager().isCoolingDown(st)) return ActionResult.PASS;
        if (world instanceof ServerWorld sw) {
            user.getItemCooldownManager().set(st, 400);
            for (int i = 0; i < 3; i++) {
                sw.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
                        SoundCategory.PLAYERS, 1.2f, 0.8f + i * 0.25f);
            }
            sw.spawnParticles(ParticleTypes.NOTE, user.getX(), user.getY() + 2.0, user.getZ(), 10, 0.6, 0.3, 0.6, 1.0);
            for (StatueEntity s : sw.getEntitiesByClass(StatueEntity.class, user.getBoundingBox().expand(12), e -> true)) {
                s.calm(25, 5);
            }
            for (MonsterEntity m : sw.getEntitiesByClass(MonsterEntity.class, user.getBoundingBox().expand(12), e -> true)) {
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 160, 4));
            }
        }
        return ActionResult.SUCCESS;
    }
}
