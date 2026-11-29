package com.horrormod.client;

import com.horrormod.ChoicePayload;
import com.horrormod.DoubleJumpPayload;
import com.horrormod.HorrorMod;
import com.horrormod.ScreenPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.EntityModelLayer;

public class HorrorModClient implements ClientModInitializer {
    public static final EntityModelLayer MONSTER_LAYER = new EntityModelLayer(HorrorMod.id("monster"), "main");
    public static final EntityModelLayer STATUE_LAYER = new EntityModelLayer(HorrorMod.id("statue"), "main");

    private boolean wasDown = false;
    private boolean groundedLastTick = true;
    private boolean usedInAir = false;
    private boolean wasSwap = false;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(MONSTER_LAYER, MonsterModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(STATUE_LAYER, StatueModel::getTexturedModelData);
        EntityRendererRegistry.register(HorrorMod.MONSTER, MonsterRenderer::new);
        EntityRendererRegistry.register(HorrorMod.STATUE, StatueRenderer::new);

        // Меню от сервера: диалог, вопросы, выбор способности.
        ClientPlayNetworking.registerGlobalReceiver(ScreenPayload.ID, (payload, ctx) -> {
            MinecraftClient c = ctx.client();
            if (payload.kind() == 9) {
                if (c.currentScreen instanceof HorrorScreen) c.setScreen(null);
                return;
            }
            if (c.currentScreen instanceof HorrorScreen hs) hs.update(payload);
            else c.setScreen(new HorrorScreen(payload));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientPlayerEntity p = client.player;
            if (p == null) return;

            // Двойной прыжок: второе нажатие прыжка в воздухе (сервер проверяет способность и перезарядку).
            boolean down = client.options.jumpKey.isPressed();
            boolean onGround = p.isOnGround();
            if (onGround || p.isTouchingWater() || p.isClimbing()) {
                usedInAir = false;
            } else if (down && !wasDown && !groundedLastTick && !usedInAir && !p.getAbilities().flying) {
                usedInAir = true;
                ClientPlayNetworking.send(new DoubleJumpPayload());
            }
            groundedLastTick = onGround;
            wasDown = down;

            // Статуэтка в руке + клавиша F (смена рук): открывается меню вопросов.
            boolean swap = client.options.swapHandsKey.isPressed();
            if (swap && !wasSwap && client.currentScreen == null) {
                if (p.getMainHandStack().isOf(HorrorMod.STATUE_ITEM) || p.getOffHandStack().isOf(HorrorMod.STATUE_ITEM)) {
                    ClientPlayNetworking.send(new ChoicePayload(3, 0));
                }
            }
            wasSwap = swap;
        });
    }
}
