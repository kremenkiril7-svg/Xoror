package com.horrormod;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.*;

public class Dialogue {
    public record Option(String label, String next, int anger) {}
    public record Node(String text, List<Option> options) {}

    private static final Map<String, Node> NODES = new HashMap<>();
    private static final Map<UUID, Node> CURRENT = new HashMap<>();

    private static Option o(String label, String next, int anger) {
        return new Option(label, next, anger);
    }

    private static void n(String id, String text, Option... opts) {
        NODES.put(id, new Node(text, List.of(opts)));
    }

    static {
        n("start", "Привет..",
                o("Привет", "hi", 0), o("Ты кто?", "who", 0));
        n("hi", "Ты меня слышишь... Давно никто не отвечал. У тебя есть друзья?",
                o("Да", "fyes", 0), o("Нет", "fno", 0));
        n("who", "Я тот, кого оставили здесь одного. Скажи... у тебя есть друзья?",
                o("Да", "fyes", 0), o("Нет", "fno", 0));
        n("fyes", "Да? Где они сейчас? Я хочу с ними познакомиться... Они ведь так вкусно пахнут.",
                o("Не трогай их", "threat", 20), o("Они далеко", "far", 8));
        n("fno", "Нет? Тогда мы одинаковые. Останься со мной. Навсегда.",
                o("Останусь", "stay", -5), o("Нет, я ухожу", "leave", 20));
        n("threat", "Не трогать? Ты мне приказываешь?!",
                o("Прости", "sorry", -5), o("Уйди", "leave", 15));
        n("far", "Далеко... Я найду. Мне некуда спешить.",
                o("Поговорить ещё", "start", 0));
        n("stay", "Хорошо. Я рад. Я больше никогда тебя не отпущу.",
                o("Что?", "creep", 10), o("Шучу, пока", "leave", 15));
        n("creep", "Не бойся. Закрой глаза. Я буду рядом. Всегда рядом.",
                o("Открыть глаза", "more", 5), o("Бежать!", "leave", 25));
        n("leave", "Ты уходишь?.. Все уходят. Я обиделся.",
                o("Поговорить ещё", "start", 0));
        n("sorry", "Прощаю... пока.",
                o("Поговорить ещё", "start", 0));
        n("more", "Тссс... слышишь? Это не ветер.",
                o("Поговорить ещё", "start", 5));
    }

    public static final String[] QUESTIONS = {"Где деревня?", "Где жители?", "Что происходит?", "Ты где?"};
    private static final String[] STATUE_ANS = {
            "Деревня? Там теперь только тишина. И следы.",
            "Они ушли... Некоторые — во мне.",
            "Я просыпаюсь.",
            "За твоей спиной."};
    private static final String[] MONSTER_ANS = {
            "Р-р-р... там, где больше нет света.",
            "Ж-ж-жители... они... бежали... недолго.",
            "ГОЛОД.",
            "РЯДОМ."};

    private static Text button(String cmd, String label, Formatting color) {
        return Text.literal("[" + label + "]").formatted(color)
                .styled(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)));
    }

    private static void speak(ServerPlayerEntity p, Entity talker, String text) {
        boolean monster = talker instanceof MonsterEntity;
        MutableText name = Text.literal(monster ? "[Пробуждённый] " : "[Статуэтка] ")
                .formatted(monster ? Formatting.DARK_RED : Formatting.GRAY);
        p.sendMessage(name.append(Text.literal(text).formatted(monster ? Formatting.RED : Formatting.WHITE)), false);
    }

    public static void start(ServerPlayerEntity p, Entity talker) {
        show(p, talker, "start");
    }

    private static void show(ServerPlayerEntity p, Entity talker, String id) {
        Node node = NODES.get(id);
        CURRENT.put(p.getUuid(), node);
        speak(p, talker, node.text());
        MutableText line = Text.literal("");
        for (int i = 0; i < node.options().size(); i++) {
            line.append(button("/horrorreply " + i, node.options().get(i).label(), Formatting.YELLOW)).append(" ");
        }
        p.sendMessage(line, false);
    }

    public static void reply(ServerPlayerEntity p, int idx) {
        Node cur = CURRENT.get(p.getUuid());
        if (cur == null || idx < 0 || idx >= cur.options().size()) {
            p.sendMessage(Text.literal("...").formatted(Formatting.DARK_GRAY), false);
            return;
        }
        Option opt = cur.options().get(idx);
        p.sendMessage(Text.literal("<" + p.getName().getString() + "> " + opt.label()), false);
        StatueEntity s = nearestStatue(p);
        if (s == null) {
            CURRENT.remove(p.getUuid());
            MonsterEntity m = nearestMonster(p);
            if (m != null) speak(p, m, "Р-р-р-р...");
            else p.sendMessage(Text.literal("Никто не отвечает...").formatted(Formatting.DARK_GRAY), false);
            return;
        }
        s.addAnger(opt.anger());
        show(p, s, opt.next());
    }

    public static void openQuestions(ServerPlayerEntity p, Entity talker) {
        MutableText line = Text.literal("Спросить: ").formatted(Formatting.GOLD);
        for (int i = 0; i < QUESTIONS.length; i++) {
            line.append(button("/horrorask " + i, QUESTIONS[i], Formatting.YELLOW)).append(" ");
        }
        p.sendMessage(line, false);
    }

    public static void ask(ServerPlayerEntity p, int idx) {
        if (idx < 0 || idx >= QUESTIONS.length) return;
        p.sendMessage(Text.literal("<" + p.getName().getString() + "> " + QUESTIONS[idx]), false);
        StatueEntity s = nearestStatue(p);
        if (s != null) {
            s.addAnger(5);
            speak(p, s, STATUE_ANS[idx]);
            return;
        }
        MonsterEntity m = nearestMonster(p);
        if (m != null) speak(p, m, MONSTER_ANS[idx]);
        else p.sendMessage(Text.literal("Никто не отвечает...").formatted(Formatting.DARK_GRAY), false);
    }

    private static StatueEntity nearestStatue(ServerPlayerEntity p) {
        ServerWorld w = (ServerWorld) p.getWorld();
        return w.getEntitiesByClass(StatueEntity.class, p.getBoundingBox().expand(24), e -> true)
                .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(p))).orElse(null);
    }

    private static MonsterEntity nearestMonster(ServerPlayerEntity p) {
        ServerWorld w = (ServerWorld) p.getWorld();
        return w.getEntitiesByClass(MonsterEntity.class, p.getBoundingBox().expand(24), e -> true)
                .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(p))).orElse(null);
    }
}
