package com.horrormod.client;

import com.horrormod.HorrorMod;
import com.horrormod.StatueEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

public class StatueRenderer extends MobEntityRenderer<StatueEntity, StatueRenderState, StatueModel> {
    private static final Identifier CALM = HorrorMod.id("textures/entity/statue.png");
    private static final Identifier ANGRY = HorrorMod.id("textures/entity/statue_angry.png");

    public StatueRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new StatueModel(ctx.getPart(HorrorModClient.STATUE_LAYER)), 0.4f);
    }

    @Override
    public StatueRenderState createRenderState() {
        return new StatueRenderState();
    }

    @Override
    public void updateRenderState(StatueEntity entity, StatueRenderState state, float tickDelta) {
        super.updateRenderState(entity, state, tickDelta);
        state.anger = entity.getAnger();
    }

    @Override
    public Identifier getTexture(StatueRenderState state) {
        return state.anger >= 50 ? ANGRY : CALM;
    }
}
