package com.horrormod;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

// Диалоги и вопросы. Тексты лежат в data/horrormod/dialogue/*.txt (800+ реплик).
public class Dialogue {
    public record Topic(String label, List<String> calm, List<String> tense, List<String> rage) {}
    public record Question(String text, List<String> s, List<String> k, List<String> m) {}

    private record Opt(int type, int idx) {} // 0 тема, 1 комплимент, 2 грубость, 3 уйти

    private static class Session {
        UUID target;
        final List<Opt> opts = new ArrayList<>();
    }

    public static final String STATUE_NAME = "Статуэтка";
    public static final String MONSTER_NAME = "Пробуждённый";

    private static final List<Topic> TOPICS = new ArrayList<>();
    private static final List<Question> QUESTIONS = new ArrayList<>();
    private static final Map<String, List<String>> LISTS = new HashMap<>();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Random RNG = new Random();

    // ---------- загрузка текстов ----------
    private static int curType = 0; // 0 ничего, 1 тема, 2 вопрос, 3 список
    private static String curLabel = "";
    private static List<String> cc, tt, rr, ss, kk, mm, curList;

    public static void load() {
        TOPICS.clear();
        QUESTIONS.clear();
        LISTS.clear();
        for (String f : new String[]{"topics1", "topics2", "topics3", "misc", "questions"}) {
            try (InputStream in = Dialogue.class.getResourceAsStream("/data/horrormod/dialogue/" + f + ".txt")) {
                if (in == null) continue;
                parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (Exception e) {
                HorrorMod.LOGGER.error("Не удалось прочитать диалоги " + f, e);
            }
        }
        if (TOPICS.isEmpty()) {
            TOPICS.add(new Topic("Привет", List.of("Привет..."), List.of("Что?"), List.of("УХОДИ!")));
        }
        HorrorMod.LOGGER.info("Диалогов загружено: тем " + TOPICS.size() + ", вопросов " + QUESTIONS.size());
    }

    private static void flush() {
        if (curType == 1) TOPICS.add(new Topic(curLabel, cc, tt, rr));
        if (curType == 2) QUESTIONS.add(new Question(curLabel, ss, kk, mm));
        curType = 0;
    }

    private static void parse(String text) {
        curType = 0;
        for (String raw : text.split("\n")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("@topic ")) {
                flush();
                curType = 1;
                curLabel = line.substring(7).strip();
                cc = new ArrayList<>();
                tt = new ArrayList<>();
                rr = new ArrayList<>();
            } else if (line.startsWith("@question ")) {
                flush();
                curType = 2;
                curLabel = line.substring(10).strip();
                ss = new ArrayList<>();
                kk = new ArrayList<>();
                mm = new ArrayList<>();
            } else if (line.startsWith("@list ")) {
                flush();
                curType = 3;
                curList = LISTS.computeIfAbsent(line.substring(6).strip(), k -> new ArrayList<>());
            } else if (curType == 1 && line.startsWith("c:")) cc.add(line.substring(2).strip());
            else if (curType == 1 && line.startsWith("t:")) tt.add(line.substring(2).strip());
            else if (curType == 1 && line.startsWith("r:")) rr.add(line.substring(2).strip());
            else if (curType == 2 && line.startsWith("s:")) ss.add(line.substring(2).strip());
            else if (curType == 2 && line.startsWith("k:")) kk.add(line.substring(2).strip());
            else if (curType == 2 && line.startsWith("m:")) mm.add(line.substring(2).strip());
            else if (curType == 3 && line.startsWith("- ")) curList.add(line.substring(2).strip());
        }
        flush();
    }

    private static String pick(String list) {
        List<String> l = LISTS.get(list);
        if (l == null || l.isEmpty()) return "...";
        return l.get(RNG.nextInt(l.size()));
    }

    private static String pickFrom(List<String> l) {
        return (l == null || l.isEmpty()) ? "..." : l.get(RNG.nextInt(l.size()));
    }

    private static List<Integer> shuffled(int n) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(i);
        Collections.shuffle(l, RNG);
        return l;
    }

    // ---------- меню диалога ----------
    public static void open(ServerPlayerEntity p, StatueEntity s) {
        String greet = switch (s.getMood()) {
            case 3 -> pick("greet_kind");
            case 2 -> pick("greet_rage");
            case 1 -> pick("greet_tense");
            default -> pick("greet_calm");
        };
        sendDialogue(p, s, greet);
    }

    private static void sendDialogue(ServerPlayerEntity p, StatueEntity s, String text) {
        Session ses = SESSIONS.computeIfAbsent(p.getUuid(), k -> new Session());
        ses.target = s.getUuid();
        ses.opts.clear();
        List<String> labels = new ArrayList<>();

        List<Integer> ti = shuffled(TOPICS.size());
        for (int i = 0; i < 2 && i < ti.size(); i++) {
            ses.opts.add(new Opt(0, ti.get(i)));
            labels.add(TOPICS.get(ti.get(i)).label());
        }
        List<String> comp = LISTS.getOrDefault("compliments", List.of());
        List<Integer> ci = shuffled(comp.size());
        for (int i = 0; i < 2 && i < ci.size(); i++) {
            ses.opts.add(new Opt(1, ci.get(i)));
            labels.add("[+] " + comp.get(ci.get(i)));
        }
        List<String> ins = LISTS.getOrDefault("insults", List.of());
        if (!ins.isEmpty() && RNG.nextInt(4) == 0) {
            int k = RNG.nextInt(ins.size());
            ses.opts.add(new Opt(2, k));
            labels.add("[-] " + ins.get(k));
        }
        ses.opts.add(new Opt(3, 0));
        labels.add("Уйти");

        ServerPlayNetworking.send(p, new ScreenPayload(0, STATUE_NAME, text,
                String.join("\n", labels), s.getAnger() + "," + s.getFriend()));
    }

    private static void dialogueChoice(ServerPlayerEntity p, int idx) {
        Session ses = SESSIONS.get(p.getUuid());
        if (ses == null || idx < 0 || idx >= ses.opts.size()) return;
        ServerWorld w = (ServerWorld) p.getWorld();
        Entity e = ses.target == null ? null : w.getEntity(ses.target);
        if (!(e instanceof StatueEntity s) || !s.isAlive() || s.squaredDistanceTo(p) > 400) {
            close(p);
            return;
        }
        Opt o = ses.opts.get(idx);
        String line;
        switch (o.type()) {
            case 0 -> {
                Topic t = TOPICS.get(o.idx());
                int mood = s.getMood();
                if (mood == 3) line = RNG.nextBoolean() ? pick("kind") : pickFrom(t.calm());
                else line = pickFrom(mood == 0 ? t.calm() : mood == 1 ? t.tense() : t.rage());
                if (!s.isKind()) s.addAnger(2);
            }
            case 1 -> {
                boolean was = s.isKind();
                s.addFriend(2);
                s.addAnger(-3);
                if (!was && s.isKind()) {
                    s.becomeKind(w);
                    line = pick("became_kind");
                } else if (s.isKind()) {
                    line = pick("kind");
                } else {
                    line = pick("compliment_replies");
                }
            }
            case 2 -> {
                s.addAnger(10);
                s.addFriend(-4);
                line = pick("insult_replies");
            }
            default -> {
                close(p);
                return;
            }
        }
        if (s.isRemoved() || s.isConverted()) {
            close(p);
            return;
        }
        sendDialogue(p, s, line);
    }

    // ---------- меню вопросов ----------
    private static List<String> questionLabels() {
        List<String> l = new ArrayList<>();
        for (Question q : QUESTIONS) l.add(q.text());
        return l;
    }

    private static void sendQuestions(ServerPlayerEntity p, String speaker, String text, int anger, int friend) {
        ServerPlayNetworking.send(p, new ScreenPayload(1, speaker, text,
                String.join("\n", questionLabels()), anger + "," + friend));
    }

    public static void showQuestions(ServerPlayerEntity p) {
        ServerWorld w = (ServerWorld) p.getWorld();
        StatueEntity s = nearest(w, StatueEntity.class, p, 24);
        MonsterEntity m = nearest(w, MonsterEntity.class, p, 24);
        if (m != null && (s == null || m.squaredDistanceTo(p) < s.squaredDistanceTo(p))) {
            sendQuestions(p, MONSTER_NAME, "...", 100, 0);
        } else {
            sendQuestions(p, STATUE_NAME, pick("ask_intro"), s == null ? 0 : s.getAnger(), s == null ? 0 : s.getFriend());
        }
    }

    private static void question(ServerPlayerEntity p, int idx) {
        if (idx < 0 || idx >= QUESTIONS.size()) return;
        Question q = QUESTIONS.get(idx);
        ServerWorld w = (ServerWorld) p.getWorld();
        StatueEntity s = nearest(w, StatueEntity.class, p, 24);
        MonsterEntity m = nearest(w, MonsterEntity.class, p, 24);
        if (m != null && (s == null || m.squaredDistanceTo(p) < s.squaredDistanceTo(p))) {
            sendQuestions(p, MONSTER_NAME, pickFrom(q.m()), 100, 0);
            return;
        }
        int mood = s == null ? 0 : s.getMood();
        String text;
        if (mood == 3) text = pickFrom(q.k());
        else {
            List<String> l = q.s();
            text = l.isEmpty() ? "..." : l.get(Math.min(mood, l.size() - 1));
        }
        if (s != null && !s.isKind()) s.addAnger(1);
        sendQuestions(p, STATUE_NAME, text, s == null ? 0 : s.getAnger(), s == null ? 0 : s.getFriend());
    }

    // ---------- выбор способности ----------
    public static void openAbilityMenu(ServerPlayerEntity p) {
        ServerPlayNetworking.send(p, new ScreenPayload(2, "Выбери способность (навсегда)",
                "Скорость: быстрый бег (Speed I)\nХалк: Сила II\nЛетун: двойной прыжок, перезарядка 15 сек",
                "Скорость\nХалк\nЛетун", "0,0"));
    }

    private static void ability(ServerPlayerEntity p, int idx) {
        if (idx < 0 || idx >= HorrorMod.ABILITIES.length) return;
        if (HorrorMod.getAbility(p) != null) {
            close(p);
            return;
        }
        p.addCommandTag("horror_" + HorrorMod.ABILITIES[idx]);
        HorrorMod.applyAbility(p);
        p.sendMessage(Text.literal("Способность выбрана!").formatted(Formatting.GREEN), false);
        close(p);
    }

    // ---------- общее ----------
    public static void close(ServerPlayerEntity p) {
        SESSIONS.remove(p.getUuid());
        ServerPlayNetworking.send(p, new ScreenPayload(9, "", "", "", "0,0"));
    }

    public static void handleChoice(ServerPlayerEntity p, int kind, int idx) {
        switch (kind) {
            case 0 -> dialogueChoice(p, idx);
            case 1 -> question(p, idx);
            case 2 -> ability(p, idx);
            case 3 -> {
                if (p.getMainHandStack().isOf(HorrorMod.STATUE_ITEM) || p.getOffHandStack().isOf(HorrorMod.STATUE_ITEM)) {
                    showQuestions(p);
                }
            }
            default -> {}
        }
    }

    private static <T extends Entity> T nearest(ServerWorld w, Class<T> c, ServerPlayerEntity p, double r) {
        return w.getEntitiesByClass(c, p.getBoundingBox().expand(r), e -> true)
                .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(p))).orElse(null);
    }
}
