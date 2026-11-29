package com.horrormod;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

// Аптечка: лечит игрока. Если применить на статуэтку или монстра, успокаивает сразу.
public class MedkitItem extends Item {
    public MedkitItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack st = user.getStackInHand(hand);
        if (user.getHealth() >= user.getMaxHealth()) return ActionResult.PASS;
        if (!world.isClient) {
            user.heal(8.0f);
            user.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
            world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_PLAYER_LEVELUP,
                    SoundCategory.PLAYERS, 0.6f, 1.6f);
            if (!user.isCreative()) st.decrement(1);
        }
        return ActionResult.SUCCESS;
    }
}
