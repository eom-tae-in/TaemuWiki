import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 99-08 종합 퀴즈와 회독 체크표 실습: 볼트의 "다시 풀 거리"(퀴즈·종합 문제·요약·셀프 체크·면접 질문)를 세고,
 * 하루에 읽는 노트 수에 따라 1·3·7·21일 복습이 언제 얼마나 몰리는지 달력으로 계산해요. --md를 주면 회독 체크표를 찍어요.
 * 실행(볼트의 _examples/99-08에서): java -Dstdout.encoding=UTF-8 RecallLab.java [--md] [--start=2026-11-02]
 * 한글 폴더 이름을 읽으므로 UTF-8 로캘이 필요해요(맥·대부분의 리눅스 기본. 아니면 LC_ALL=C.UTF-8). 파일은 읽기만 해요.
 */
public class RecallLab {
    static final int[] GAPS = {1, 3, 7, 21};

    record Note(String part, String id, String file, String title, boolean star, int quizzes, int summary, int checks, int interview) {}

    record Part(String id, String name, String map, int synth) {}

    public static void main(String[] args) throws IOException {
        boolean md = List.of(args).contains("--md");
        LocalDate start = Stream.of(args).filter(a -> a.startsWith("--start=")).findFirst().map(a -> LocalDate.parse(a.substring(8)))
                .orElse(LocalDate.of(2026, 11, 2));               // 날짜를 고정해야 몇 번을 돌려도 같은 달력이 나와요
        Path vault = Path.of(Stream.of(args).filter(a -> !a.startsWith("--")).findFirst().orElse("../..")).toAbsolutePath().normalize();

        Map<String, Part> parts = new TreeMap<>();
        List<Note> notes = new ArrayList<>();
        Map<String, String> marks = new TreeMap<>();             // 지도 표의 ⭐🎬🔬 표시
        List<Path> dirs;
        try (Stream<Path> s = Files.list(vault)) {
            dirs = s.filter(p -> Files.isDirectory(p) && p.getFileName().toString().matches("\\d\\d_.*")).sorted().toList();
        }
        for (Path d : dirs) {
            String pid = d.getFileName().toString().substring(0, 2);
            List<Path> mds;
            try (Stream<Path> s = Files.list(d)) { mds = s.filter(p -> p.getFileName().toString().matches("\\d\\d-\\d\\d_.*\\.md")).sorted().toList(); }
            String map = null;
            for (Path p : mds) {
                if (!p.getFileName().toString().substring(3, 5).equals("00")) continue;
                map = stem(p);
                for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                    if (!line.startsWith("| `")) continue;
                    String[] c = line.replace("\\|", "¦").split("\\|");
                    if (c.length > 4) marks.put(c[1].replace("`", "").strip(), c[4].strip());
                }
            }
            Path syn = vault.resolve("_설계문서/종합문제/" + pid + ".md");
            int synth = Files.exists(syn) ? (int) Pattern.compile("(?m)^> \\[!example\\]- 🧩 종합 \\d+").matcher(Files.readString(syn, StandardCharsets.UTF_8)).results().count() : 0;
            parts.put(pid, new Part(pid, d.getFileName().toString().substring(3).replace('_', ' '), map, synth));
            for (Path p : mds) {
                String id = p.getFileName().toString().substring(0, 5);
                if (id.endsWith("-00")) continue;
                notes.add(read(p, pid, id, marks.getOrDefault(id, "").contains("⭐")));
            }
        }
        if (md) { markdown(parts, notes); return; }
        report(parts, notes, start);
    }

    static String stem(Path p) { String f = p.getFileName().toString(); return f.substring(0, f.length() - 3); }

    static Note read(Path p, String pid, String id, boolean star) throws IOException {
        List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
        String title = stem(p);
        int quizzes = 0, summary = 0, checks = 0, interview = 0;
        boolean code = false, inSummary = false, inCheck = false;
        for (String l : lines) {
            if (l.startsWith("title:") && title.equals(stem(p))) title = l.substring(6).strip();
            if (l.startsWith("```") || l.startsWith("> ```")) code = !code;
            if (code) continue;
            if (l.matches("> \\[!\\w+\\]-? 🧩 퀴즈( \\d+)?[ :—].*")) quizzes++;
            if (l.contains("[!success] 📌")) { inSummary = true; continue; }
            if (inSummary && !l.startsWith(">")) inSummary = false;
            if (inSummary && l.matches(">\\s*\\d+\\.\\s.*")) summary++;
            if (l.startsWith("## ") || l.startsWith("> [!")) inCheck = l.startsWith("## ") && l.contains("✅");   // "## N. ✅ 스스로 설명해 보기" 절 안만
            if (inCheck && l.startsWith("- [ ] ")) checks++;
            if (l.startsWith("> [!question]- Q.")) interview++;
        }
        return new Note(pid, id, stem(p), title, star, quizzes, summary, checks, interview);
    }

    // ───────────── 보고 ─────────────
    static void report(Map<String, Part> parts, List<Note> notes, LocalDate start) {
        int quiz = notes.stream().mapToInt(Note::quizzes).sum(), sum = notes.stream().mapToInt(Note::summary).sum();
        int chk = notes.stream().mapToInt(Note::checks).sum(), iv = notes.stream().mapToInt(Note::interview).sum();
        int syn = parts.values().stream().mapToInt(Part::synth).sum();
        long star = notes.stream().filter(Note::star).count();
        System.out.printf("① 다시 풀 거리 — 노트 %d개(⭐ %d개, 파트 %d개)%n", notes.size(), star, parts.size());
        System.out.printf("  🧩 노트 퀴즈 %d개 · 🧩 파트 종합 문제 %d개(%d개 파트) · 📌 요약 줄 %,d개 · ✅ 셀프 체크 %,d개 · 🎤 면접 질문 %d개 · 합계 %,d개%n",
                quiz, syn, parts.values().stream().filter(p -> p.synth() > 0).count(), sum, chk, iv, quiz + syn + sum + chk + iv);
        System.out.println("  파트별(노트/퀴즈/종합/🎤): " + parts.values().stream().map(p -> {
            List<Note> ns = notes.stream().filter(n -> n.part().equals(p.id())).toList();
            return p.id() + " " + ns.size() + "/" + ns.stream().mapToInt(Note::quizzes).sum() + "/" + p.synth() + "/" + ns.stream().mapToInt(Note::interview).sum();
        }).collect(Collectors.joining(" · ")));
        System.out.printf("  노트 하나에: 퀴즈 중앙값 %d개 · 📌 요약 중앙값 %d줄 · ✅ 중앙값 %d개 · 🎤 중앙값 %d개%n",
                med(notes.stream().mapToInt(Note::quizzes).toArray()), med(notes.stream().mapToInt(Note::summary).toArray()),
                med(notes.stream().mapToInt(Note::checks).toArray()), med(notes.stream().mapToInt(Note::interview).toArray()));
        System.out.println("② 장치가 빠진 노트(사용 설명서 00·부록 99 제외) — 퀴즈 2개 미만: " + list(notes, n -> n.quizzes() < 2) + " · 📌 없음: " + list(notes, n -> n.summary() == 0)
                + " · ✅ 없음: " + list(notes, n -> n.checks() == 0) + " · 🎤 없음: " + list(notes, n -> n.interview() == 0));

        System.out.println("③ 1·3·7·21일 복습 달력 — " + start + "(" + start.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN)
                + ")부터 00 → 28 순서로(부록 99는 찾아보기용이라 빼요), 노트마다 📌 요약 복습 3분·종합 문제가 있는 파트마다 20분으로 잡고 계산");
        List<Note> order = notes.stream().filter(n -> !n.part().equals("99")).toList();   // 이미 파트·번호 순서예요
        for (int pace : new int[]{1, 2, 3, 5}) {
            Map<LocalDate, Integer> noteRev = new TreeMap<>(), partRev = new TreeMap<>();
            LocalDate last = start;
            for (int i = 0; i < order.size(); i++) {
                LocalDate day = start.plusDays(i / pace);
                last = day;
                for (int g : GAPS) noteRev.merge(day.plusDays(g), 1, Integer::sum);
                boolean partEnd = i == order.size() - 1 || !order.get(i + 1).part().equals(order.get(i).part());
                if (partEnd && parts.get(order.get(i).part()).synth() > 0) for (int g : GAPS) partRev.merge(day.plusDays(g), 1, Integer::sum);
            }
            LocalDate end = noteRev.keySet().stream().reduce((a, b) -> b).orElse(last);
            Map<LocalDate, Integer> minutes = new TreeMap<>();
            noteRev.forEach((d, n) -> minutes.merge(d, n * 3, Integer::sum));
            partRev.forEach((d, n) -> minutes.merge(d, n * 20, Integer::sum));
            Map.Entry<LocalDate, Integer> busiest = null;          // 가장 많은 날(같으면 이른 날)
            for (var e : minutes.entrySet()) if (busiest == null || e.getValue() > busiest.getValue()) busiest = e;
            long studyDays = java.time.temporal.ChronoUnit.DAYS.between(start, last) + 1;
            int steady = minutes.getOrDefault(start.plusDays(30), 0);
            System.out.printf("  하루 %d편: 새 노트는 %s에 끝(%d일) · 마지막 복습 %s · 복습이 가장 많은 날 %s %d분 · 30일째 복습 %d분 · 복습 합계 %,d분(%.1f시간)%n",
                    pace, last, studyDays, end, busiest.getKey(), busiest.getValue(), steady,
                    minutes.values().stream().mapToInt(i -> i).sum(), minutes.values().stream().mapToInt(i -> i).sum() / 60.0);
        }
        LocalDate d = LocalDate.of(2026, 2, 26);
        System.out.print("  날짜 계산 확인: " + d + " 끝 → ");
        for (int g : GAPS) System.out.print(d.plusDays(g) + "(" + d.plusDays(g).getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN) + ") ");
        System.out.println("— 2월 28일 다음은 3월 1일(2026년은 윤년이 아니에요)");

        System.out.println("④ SM-2(간격 반복 알고리즘의 고전)로 한 문제의 다음 복습 간격 계산 — 점수 q: 5 완벽 · 4 망설인 뒤 맞힘 · 3 아주 어렵게 맞힘 · 2 이하 틀림(EF는 그대로 두고 처음부터)");
        for (int[] qs : new int[][]{{5, 5, 5, 5, 5}, {4, 4, 4, 4, 4}, {3, 3, 3, 3, 3}, {5, 4, 2, 4, 5}}) {
            double ef = 2.5;                                       // 쉬움 정도(Easiness Factor), 처음 2.5
            int n = 0, interval = 0, total = 0;                    // n: 연속으로 맞힌 횟수
            StringBuilder sb = new StringBuilder();
            for (int q : qs) {
                if (q < 3) { n = 0; interval = 1; }                // 틀리면 처음부터(내일 다시), EF는 그대로
                else {
                    interval = n == 0 ? 1 : n == 1 ? 6 : (int) Math.ceil(interval * ef);   // 소수면 올림
                    n++;
                    ef = Math.max(1.3, ef + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)));
                }
                total += interval;
                sb.append(String.format("%d→%d일(EF %.2f) ", q, interval, ef));
            }
            System.out.printf("  %s · 마지막 복습 날까지 %d일%n", sb.toString().strip(), total);
        }
    }

    static String list(List<Note> notes, java.util.function.Predicate<Note> bad) {
        List<String> l = notes.stream().filter(n -> !n.part().equals("99") && !n.part().equals("00")).filter(bad).map(Note::id).toList();
        return l.isEmpty() ? "없음" : l.size() + "개(" + l.stream().limit(8).collect(Collectors.joining(", ")) + (l.size() > 8 ? " …" : "") + ")";
    }

    static int med(int[] a) { int[] b = a.clone(); java.util.Arrays.sort(b); return b[b.length / 2]; }

    // ───────────── --md: 회독 체크표 ─────────────
    static void markdown(Map<String, Part> parts, List<Note> notes) {
        System.out.println(parts.values().stream().filter(p -> p.synth() > 0 && p.map() != null)
                .map(p -> "[[" + p.map() + "#🧩 파트 종합 문제|" + p.id() + " " + p.name() + "]]").collect(Collectors.joining(" · ")));
        System.out.println("<!-- 체크표 -->");
        for (Part p : parts.values()) {
            List<Note> ns = notes.stream().filter(n -> n.part().equals(p.id())).toList();
            if (ns.isEmpty()) continue;
            long star = ns.stream().filter(Note::star).count();
            int quiz = ns.stream().mapToInt(Note::quizzes).sum(), iv = ns.stream().mapToInt(Note::interview).sum();
            String where = p.map() == null ? "" : " · [[" + p.map() + "#🧩 파트 종합 문제|🧩 종합 문제 " + p.synth() + "개]]";
            System.out.printf("> [!todo]- %s %s — 노트 %d개%s · 퀴즈 %d개 · 🎤 %d개%s%n", p.id(), p.name(), ns.size(), star > 0 ? " (⭐ " + star + ")" : "", quiz, iv,
                    p.synth() > 0 ? " · 종합 " + p.synth() + "개" : "");
            System.out.println("> | 노트 | ⭐ | 🌱 1회독 | 🌳 2회독 | 💎 3회독 |");
            System.out.println("> |---|:-:|:-:|:-:|:-:|");
            for (Note n : ns) System.out.printf("> | [[%s\\|%s %s]] | %s |  |  |  |%n", n.file(), n.id(), n.title().replace("|", "¦"), n.star() ? "⭐" : "");
            System.out.println(">");
            if (p.id().equals("99")) { System.out.println("> 부록은 필요할 때 찾아보는 곳이라 복습 일정은 두지 않아요. 99-08의 이 표로 볼트 전체 회독을 관리해요."); System.out.println(); continue; }
            System.out.printf("> **파트 복습** — 파트를 끝낸 날: ____%s%n", where);
            System.out.println("> - [ ] 1일 뒤: 노트마다 📌 한 장 요약을 소리 내어 설명 + 🧩 퀴즈 다시 풀기");
            System.out.println("> - [ ] 3일 뒤: " + (p.synth() > 0 ? "파트 지도의 🧩 종합 문제 " + p.synth() + "개를 답을 가리고 풀기" : "📌 요약에서 막혔던 줄만 본문 다시 읽기"));
            System.out.println("> - [ ] 7일 뒤: " + (iv > 0 ? "🎤 면접 질문 " + iv + "개 중 ⭐ 노트의 것을 소리 내어 답하기" : "✅ 셀프 체크를 소리 내어 답하기"));
            System.out.println("> - [ ] 21일 뒤: ✅ 셀프 체크 전부 + 그동안 틀린 문제만 다시");
            System.out.println();
        }
    }
}
