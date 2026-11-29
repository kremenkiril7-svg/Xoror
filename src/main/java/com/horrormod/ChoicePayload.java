package com.horrormod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

// Клиент -> сервер: нажата кнопка в меню. kind: 0 диалог, 1 вопрос, 2 способность, 3 открыть вопросы (клавиша F).
public record ChoicePayload(int kind, int index) implements CustomPayload {
    public static final CustomPayload.Id<ChoicePayload> ID = new CustomPayload.Id<>(HorrorMod.id("choice"));
    public static final PacketCodec<RegistryByteBuf, ChoicePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, ChoicePayload::kind,
            PacketCodecs.VAR_INT, ChoicePayload::index,
            ChoicePayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
