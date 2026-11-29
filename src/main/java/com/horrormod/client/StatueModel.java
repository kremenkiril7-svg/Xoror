package com.horrormod.client;

import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.util.math.MathHelper;

public class StatueModel extends EntityModel<StatueRenderState> {
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public StatueModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-4, -8, -4, 8, 8, 8),
                ModelTransform.pivot(0, 12, 0));
        root.addChild("body", ModelPartBuilder.create().uv(16, 16).cuboid(-4, 0, -2, 8, 12, 4),
                ModelTransform.pivot(0, 12, 0));
        root.addChild("right_arm", ModelPartBuilder.create().uv(40, 16).cuboid(-3, -2, -2, 3, 12, 4),
                ModelTransform.pivot(-4, 14, 0));
        root.addChild("left_arm", ModelPartBuilder.create().uv(40, 16).cuboid(0, -2, -2, 3, 12, 4),
                ModelTransform.pivot(4, 14, 0));
        root.addChild("right_leg", ModelPartBuilder.create().uv(0, 16).cuboid(-2, 0, -2, 4, 12, 4),
                ModelTransform.pivot(-2, 12, 0));
        root.addChild("left_leg", ModelPartBuilder.create().uv(16, 48).cuboid(-2, 0, -2, 4, 12, 4),
                ModelTransform.pivot(2, 12, 0));
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void setAngles(StatueRenderState state) {
        super.setAngles(state);
        float k = state.anger / 100f;
        head.yaw = state.relativeHeadYaw * 0.017453292f;
        head.pitch = state.pitch * 0.017453292f;
        // руки поднимаются, когда она злится; голова дрожит
        rightArm.pitch = -1.6f * k;
        leftArm.pitch = -1.6f * k;
        if (state.anger > 50) {
            head.yaw += MathHelper.sin(state.age * 2.7f) * 0.08f * k;
            head.roll = MathHelper.sin(state.age * 3.1f) * 0.1f * k;
        }
    }
}
