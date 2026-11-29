package com.horrormod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public record DoubleJumpPayload() implements CustomPayload {
    public static final CustomPayload.Id<DoubleJumpPayload> ID = new CustomPayload.Id<>(HorrorMod.id("double_jump"));
    public static final PacketCodec<RegistryByteBuf, DoubleJumpPayload> CODEC = PacketCodec.unit(new DoubleJumpPayload());

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
