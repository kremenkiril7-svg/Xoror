package com.horrormod.client;

import com.horrormod.HorrorMod;
import com.horrormod.MonsterEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;

public class MonsterRenderer extends MobEntityRenderer<MonsterEntity, LivingEntityRenderState, MonsterModel> {
    private static final Identifier TEXTURE = HorrorMod.id("textures/entity/monster.png");
    private static final Identifier EYES = HorrorMod.id("textures/entity/monster_eyes.png");

    public MonsterRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new MonsterModel(ctx.getPart(HorrorModClient.MONSTER_LAYER)), 1.8f);
        this.addFeature(new Glow(this));
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    // Монстр в 1.8 раза больше.
    @Override
    public void render(LivingEntityRenderState state, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();
        matrices.scale(1.8f, 1.8f, 1.8f);
        super.render(state, matrices, vertexConsumers, light);
        matrices.pop();
    }

    @Override
    public Identifier getTexture(LivingEntityRenderState state) {
        return TEXTURE;
    }

    // Светящиеся красные глаза
    static class Glow extends EyesFeatureRenderer<LivingEntityRenderState, MonsterModel> {
        Glow(FeatureRendererContext<LivingEntityRenderState, MonsterModel> ctx) {
            super(ctx);
        }

        @Override
        public RenderLayer getEyesTexture() {
            return RenderLayer.getEyes(EYES);
        }
    }
}
