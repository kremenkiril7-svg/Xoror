package com.horrormod;

import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class StatueItem extends Item {
    public StatueItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World w = ctx.getWorld();
        if (!(w instanceof ServerWorld sw)) return ActionResult.SUCCESS;
        PlayerEntity pl = ctx.getPlayer();
        BlockPos pos = ctx.getBlockPos().offset(ctx.getSide());
        StatueEntity s = HorrorMod.STATUE.create(sw, SpawnReason.SPAWN_ITEM_USE);
        if (s == null) return ActionResult.FAIL;
        s.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                pl != null ? pl.getYaw() + 180f : 0f, 0f);
        s.addAnger(10);
        if (pl != null) s.setOwner(pl.getUuid());
        sw.spawnEntity(s);
        sw.playSound(null, pos, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, 1f, 0.5f);
        ctx.getStack().decrement(1);
        if (pl instanceof ServerPlayerEntity sp) {
            sp.sendMessage(Text.literal("Ты поставил её на землю. Shift + ПКМ, чтобы забрать обратно.")
                    .formatted(Formatting.DARK_GRAY, Formatting.ITALIC), false);
            Dialogue.open(sp, s);
        }
        return ActionResult.SUCCESS;
    }
}
