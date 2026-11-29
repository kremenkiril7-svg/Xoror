package com.horrormod.client;

import com.horrormod.ChoicePayload;
import com.horrormod.ScreenPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

// Меню диалога / вопросов / выбора способности (вместо чата).
public class HorrorScreen extends Screen {
    private static final int PER_PAGE = 6;

    private int kind;
    private String speaker;
    private String text;
    private List<String> options = new ArrayList<>();
    private int anger, friend;
    private int page = 0;

    public HorrorScreen(ScreenPayload p) {
        super(Text.literal(p.speaker()));
        apply(p, true);
    }

    private void apply(ScreenPayload p, boolean resetPage) {
        if (resetPage || p.kind() != kind) page = 0;
        this.kind = p.kind();
        this.speaker = p.speaker();
        this.text = p.text();
        this.options = p.options().isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(p.options().split("\n")));
        String[] m = p.meta().split(",");
        try {
            anger = Integer.parseInt(m[0]);
            friend = Integer.parseInt(m[1]);
        } catch (Exception e) {
            anger = 0;
            friend = 0;
        }
    }

    public void update(ScreenPayload p) {
        apply(p, false);
        this.clearAndInit();
    }

    private int panelWidth() {
        return Math.min(this.width - 20, 380);
    }

    @Override
    protected void init() {
        int w = panelWidth();
        int x0 = (this.width - w) / 2;
        int lines = this.textRenderer.wrapLines(Text.literal(text), w - 20).size();
        int y = 62 + lines * 10 + 12;

        if (kind == 1) {
            int start = page * PER_PAGE;
            for (int i = start; i < Math.min(options.size(), start + PER_PAGE); i++) {
                final int idx = i;
                this.addDrawableChild(ButtonWidget.builder(Text.literal(options.get(i)),
                        b -> ClientPlayNetworking.send(new ChoicePayload(1, idx)))
                        .dimensions(x0 + 10, y, w - 20, 20).build());
                y += 23;
            }
            int bw = (w - 20 - 8) / 3;
            this.addDrawableChild(ButtonWidget.builder(Text.literal("< Назад"), b -> {
                if (page > 0) {
                    page--;
                    this.clearAndInit();
                }
            }).dimensions(x0 + 10, y + 4, bw, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                    .dimensions(x0 + 14 + bw, y + 4, bw, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Далее >"), b -> {
                if ((page + 1) * PER_PAGE < options.size()) {
                    page++;
                    this.clearAndInit();
                }
            }).dimensions(x0 + 18 + bw * 2, y + 4, bw, 20).build());
        } else {
            for (int i = 0; i < options.size(); i++) {
                final int idx = i;
                this.addDrawableChild(ButtonWidget.builder(Text.literal(options.get(i)),
                        b -> ClientPlayNetworking.send(new ChoicePayload(kind, idx)))
                        .dimensions(x0 + 10, y, w - 20, 20).build());
                y += 23;
            }
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int w = panelWidth();
        int x0 = (this.width - w) / 2;
        ctx.fill(x0, 10, x0 + w, this.height - 10, 0xDD000000);
        ctx.drawBorder(x0, 10, w, this.height - 20, 0xFF660000);
        Formatting col = kind == 2 ? Formatting.GOLD : (anger >= 70 ? Formatting.DARK_RED : Formatting.GRAY);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(speaker).formatted(col, Formatting.BOLD),
                this.width / 2, 18, 0xFFFFFFFF);
        if (kind != 2) {
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("Злость: " + anger + "%").formatted(Formatting.RED), x0 + 10, 34, 0xFFFFFFFF);
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("Дружба: " + friend + "/100").formatted(Formatting.GREEN), x0 + w / 2, 34, 0xFFFFFFFF);
        }
        int ty = 56;
        for (OrderedText line : this.textRenderer.wrapLines(Text.literal(text), w - 20)) {
            ctx.drawTextWithShadow(this.textRenderer, line, x0 + 10, ty, 0xFFFFFFFF);
            ty += 10;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
