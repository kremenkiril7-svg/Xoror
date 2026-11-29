package com.horrormod.client;

import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.math.MathHelper;

// Собака-паук: 8 лап в два сустава, пасть, шипы на спине, хвост.
public class MonsterModel extends EntityModel<LivingEntityRenderState> {
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart[] upper = new ModelPart[8];
    private final ModelPart[] lower = new ModelPart[8];

    public MonsterModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.tail = root.getChild("tail");
        for (int i = 0; i < 8; i++) {
            upper[i] = root.getChild("leg" + i);
            lower[i] = upper[i].getChild("low");
        }
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body", ModelPartBuilder.create().uv(0, 40)
                .cuboid(-6, -5, -12, 12, 10, 24), ModelTransform.pivot(0, 11, 0));

        ModelPartData head = root.addChild("head", ModelPartBuilder.create().uv(0, 0)
                .cuboid(-5, -5, -10, 10, 10, 10), ModelTransform.pivot(0, 8, -12));
        head.addChild("jaw", ModelPartBuilder.create().uv(60, 0)
                .cuboid(-4, 0, -9, 8, 3, 9)
                .uv(60, 14).cuboid(-4, -4, -9, 1, 4, 1)
                .uv(60, 14).cuboid(3, -4, -9, 1, 4, 1)
                .uv(60, 14).cuboid(-1, -3, -9, 1, 3, 1),
                ModelTransform.pivot(0, 3, 0));
        // рога
        head.addChild("horn_l", ModelPartBuilder.create().uv(100, 0).cuboid(0, -7, -1, 2, 7, 2),
                ModelTransform.of(3, -4, -4, -0.4f, 0, 0.3f));
        head.addChild("horn_l2", ModelPartBuilder.create().uv(100, 0).cuboid(0, -9, -1, 2, 9, 2),
                ModelTransform.of(4, -3, -1, -0.8f, 0, 0.7f));
        head.addChild("horn_r2", ModelPartBuilder.create().uv(100, 0).cuboid(-2, -9, -1, 2, 9, 2),
                ModelTransform.of(-4, -3, -1, -0.8f, 0, -0.7f));
        head.addChild("horn_r", ModelPartBuilder.create().uv(100, 0).cuboid(-2, -7, -1, 2, 7, 2),
                ModelTransform.of(-3, -4, -4, -0.4f, 0, -0.3f));

        // шипы на спине
        for (int i = 0; i < 9; i++) {
            root.addChild("spike" + i, ModelPartBuilder.create().uv(100, 20).cuboid(-1, -9, -1, 2, 10, 2),
                    ModelTransform.of(0, 6, -10 + i * 3.2f, 0.3f, 0, 0));
        }
        // боковые шипы на плечах
        root.addChild("shoulder_l", ModelPartBuilder.create().uv(100, 20).cuboid(0, -8, -1, 2, 9, 2),
                ModelTransform.of(5, 8, -8, 0, 0, 0.9f));
        root.addChild("shoulder_r", ModelPartBuilder.create().uv(100, 20).cuboid(-2, -8, -1, 2, 9, 2),
                ModelTransform.of(-5, 8, -8, 0, 0, -0.9f));
        // шипы на хвосте
        for (int i = 0; i < 3; i++) {
            root.addChild("tspike" + i, ModelPartBuilder.create().uv(100, 20).cuboid(-1, -6, -1, 2, 7, 2),
                    ModelTransform.of(0, 8.5f - i * 1.0f, 15 + i * 4, 0.9f, 0, 0));
        }

        root.addChild("tail", ModelPartBuilder.create().uv(80, 40).cuboid(-2, -2, 0, 4, 4, 14),
                ModelTransform.of(0, 9, 12, 0.5f, 0, 0));

        float[] zs = {-9, -3, 3, 9};
        for (int i = 0; i < 8; i++) {
            int pair = i / 2;
            float side = (i % 2 == 0) ? -1f : 1f;
            ModelPartData up = root.addChild("leg" + i, ModelPartBuilder.create().uv(0, 80)
                    .cuboid(-1.5f, 0, -1.5f, 3, 5, 3),
                    ModelTransform.of(side * 6, 13, zs[pair], 0, 0, -side * 0.5f));
            up.addChild("low", ModelPartBuilder.create().uv(20, 80)
                    .cuboid(-1, 0, -1, 2, 7, 2),
                    ModelTransform.of(0, 5, 0, 0, 0, side * 0.9f));
        }
        return TexturedModelData.of(data, 128, 128);
    }

    @Override
    public void setAngles(LivingEntityRenderState state) {
        super.setAngles(state);
        float amp = state.limbAmplitudeMultiplier;
        float f = state.limbFrequency;
        for (int i = 0; i < 8; i++) {
            int pair = i / 2;
            float phase = pair * 0.9f + ((i % 2 == 0) ? 0f : 3.1416f);
            upper[i].pitch = MathHelper.cos(f * 0.8f + phase) * 1.0f * amp
                    + MathHelper.sin(state.age * 0.1f + i) * 0.04f;
            lower[i].pitch = Math.max(0f, MathHelper.sin(f * 0.8f + phase)) * 0.8f * amp;
        }
        head.yaw = state.yawDegrees * 0.017453292f;
        head.pitch = state.pitch * 0.017453292f;
        jaw.pitch = 0.25f + (MathHelper.sin(state.age * 0.15f) + 1f) * 0.18f;
        tail.yaw = MathHelper.sin(state.age * 0.1f) * 0.35f;
    }
}
