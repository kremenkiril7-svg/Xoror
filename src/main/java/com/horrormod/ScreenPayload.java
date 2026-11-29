package com.horrormod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

// Сервер -> клиент: открыть/обновить меню.
// kind: 0 диалог, 1 вопросы, 2 выбор способности, 9 закрыть меню.
// options: кнопки через перевод строки. meta: "злость,дружба".
public record ScreenPayload(int kind, String speaker, String text, String options, String meta) implements CustomPayload {
    public static final CustomPayload.Id<ScreenPayload> ID = new CustomPayload.Id<>(HorrorMod.id("screen"));
    public static final PacketCodec<RegistryByteBuf, ScreenPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, ScreenPayload::kind,
            PacketCodecs.STRING, ScreenPayload::speaker,
            PacketCodecs.STRING, ScreenPayload::text,
            PacketCodecs.STRING, ScreenPayload::options,
            PacketCodecs.STRING, ScreenPayload::meta,
            ScreenPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
