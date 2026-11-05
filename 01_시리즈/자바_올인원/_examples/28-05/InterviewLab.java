import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 28-05 면접 질문 총정리 실습: 볼트의 모든 노트에서 🎤 면접 질문을 모아 통계와 색인을 만들어요.
 * 실행(볼트의 _examples/28-05에서): java -Dstdout.encoding=UTF-8 InterviewLab.java
 *       색인 전체를 마크다운으로:    java -Dstdout.encoding=UTF-8 InterviewLab.java --index > 색인.md
 * 한글 폴더 이름을 읽으므로 UTF-8 로캘이 필요해요(맥·대부분의 리눅스 기본. 아니면 LC_ALL=C.UTF-8).
 * 파일은 읽기만 하고 아무것도 쓰지 않아요.
 */
public class InterviewLab {
    record Q(String id, String file, String part, boolean star, String text, int tails) {}

    static final Pattern ID = Pattern.compile("^id: \"([^\"]+)\"", Pattern.MULTILINE);
    static final Pattern QUESTION = Pattern.compile("^> \\[!question\\]- Q\\. (.*)$", Pattern.MULTILINE);
    static final Pattern TAIL = Pattern.compile("\\*\\*꼬리 질문\\*\\*");

    public static void main(String[] args) throws IOException {
        Path vault = Path.of(args.length > 1 ? args[1] : "../..").toAbsolutePath().normalize();
        List<Q> qs = collect(vault);
        if (args.length > 0 && args[0].equals("--index")) { printIndex(qs); return; }
        stats(vault, qs);
    }

    /** _설계문서/tools/notes.json에서 ⭐ 핵심 노트 id를 읽어요(없으면 노트 머리의 '⭐ 핵심' 표시로) */
    static java.util.Set<String> stars(Path vault) throws IOException {
        Path json = vault.resolve("_설계문서/tools/notes.json");
        java.util.Set<String> s = new java.util.HashSet<>();
        if (!Files.exists(json)) return null;
        Matcher m = Pattern.compile("\\{[^{}]*?\"id\": \"([^\"]+)\"[^{}]*?\"star\": (true|false)").matcher(Files.readString(json));
        while (m.find()) if (m.group(2).equals("true")) s.add(m.group(1));
        return s;
    }

    static List<Q> collect(Path vault) throws IOException {
        List<Q> out = new ArrayList<>();
        java.util.Set<String> starIds = stars(vault);
        List<Path> parts;
        try (Stream<Path> s = Files.list(vault)) {
            parts = s.filter(Files::isDirectory).filter(p -> p.getFileName().toString().matches("\\d\\d_.*")).sorted().toList();
        }
        for (Path part : parts) {
            List<Path> notes;
            try (Stream<Path> s = Files.list(part)) {
                notes = s.filter(p -> p.toString().endsWith(".md")).sorted().toList();
            }
            for (Path n : notes) {
                String text = Files.readString(n, StandardCharsets.UTF_8);
                Matcher id = ID.matcher(text);
                if (!id.find()) continue;
                boolean star = starIds != null ? starIds.contains(id.group(1)) : text.lines().limit(40).anyMatch(l -> l.contains("⭐ 핵심"));
                // 질문마다 그 질문 칸 안의 '꼬리 질문' 수를 세요
                String[] blocks = text.split("(?m)^(?=> \\[!question\\]- Q\\. )");
                for (String b : blocks) {
                    Matcher q = QUESTION.matcher(b);
                    if (!q.lookingAt()) continue;
                    String block = b.lines().takeWhile(l -> l.startsWith(">")).collect(Collectors.joining("\n"));
                    Matcher t = TAIL.matcher(block);
                    int tails = 0;
                    while (t.find()) tails++;
                    out.add(new Q(id.group(1), n.getFileName().toString().replaceAll("\\.md$", ""), part.getFileName().toString(), star, q.group(1).strip(), tails));
                }
            }
        }
        return out;
    }

    static void stats(Path vault, List<Q> qs) {
        long notes = qs.stream().map(Q::id).distinct().count();
        long starNotes = qs.stream().filter(Q::star).map(Q::id).distinct().count();
        int tails = qs.stream().mapToInt(Q::tails).sum();
        System.out.printf("① 볼트 %s%n  면접 질문 %d개 · 질문이 있는 노트 %d개(그중 ⭐ 핵심 노트 %d개) · 꼬리 질문 %d개(질문당 %.2f개)%n",
                vault.getFileName(), qs.size(), notes, starNotes, tails, (double) tails / qs.size());

        System.out.println("② 파트별 질문 수");
        Map<String, List<Q>> byPart = qs.stream().collect(Collectors.groupingBy(Q::part, TreeMap::new, Collectors.toList()));
        StringBuilder line = new StringBuilder("  ");
        for (var e : byPart.entrySet()) {
            String name = e.getKey().substring(3).replace('_', ' ');
            line.append(String.format("%s %s %d · ", e.getKey().substring(0, 2), name, e.getValue().size()));
            if (line.length() > 110) { System.out.println(line); line = new StringBuilder("  "); }
        }
        if (line.length() > 2) System.out.println(line);

        System.out.println("③ 질문의 모양(질문 문장에 들어 있는 말로 분류, 겹칠 수 있음)");
        Map<String, Pattern> kinds = new LinkedHashMap<>();
        kinds.put("비교(차이·vs)", Pattern.compile("차이|vs|비교|다른가|다르"));
        kinds.put("이유(왜)", Pattern.compile("왜|이유"));
        kinds.put("동작(어떻게·과정·원리)", Pattern.compile("어떻게|과정|원리|동작|내부"));
        kinds.put("선택(언제·고르·쓰나)", Pattern.compile("언제|고르|골라|선택|쓰나|쓰시겠|쓸까|어느"));
        kinds.put("장애·진단", Pattern.compile("장애|진단|느려|멈|OOM|누수|원인|문제가|안 돼"));
        kinds.put("경험·설계(하시겠어요)", Pattern.compile("하시겠|해 보셨|경험|설계하"));
        for (var k : kinds.entrySet()) {
            long n = qs.stream().filter(q -> k.getValue().matcher(q.text).find()).count();
            System.out.printf("  %-22s %3d개 (%2d%%)%n", k.getKey(), n, n * 100 / qs.size());
        }

        System.out.println("④ 질문에 자주 나온 개념(그 말이 들어 있는 질문 수)");
        String[][] concepts = {{"스레드", "스레드|thread|Thread"}, {"GC·메모리", "GC|가비지|힙|메모리|OOM|누수"}, {"String·문자", "String|문자열|문자|char"},
                {"예외", "예외|Exception|Error|throw|catch|finally"}, {"HashMap·해시", "HashMap|해시|hashCode|Hash"}, {"동기화·락", "synchronized|락|lock|Lock|volatile|원자"},
                {"클래스·객체", "클래스|객체|인스턴스|상속|인터페이스"}, {"JVM·JIT", "JVM|JIT|바이트코드|컴파일"}, {"컬렉션", "List|Set|Map|컬렉션|Queue|Deque"},
                {"람다·스트림", "람다|스트림|Stream|Optional|함수형"}, {"제네릭", "제네릭|타입 소거|와일드카드|<"}, {"버전", "자바 \\d|Java \\d|버전|LTS|JDK \\d"}};
        System.out.println("  " + Stream.of(concepts).map(c -> {
            Pattern p = Pattern.compile(c[1]);
            return c[0] + " " + qs.stream().filter(q -> p.matcher(q.text).find()).count();
        }).collect(Collectors.joining(" · ")));

        System.out.println("⑤ 꼬리 질문이 가장 많은 질문 5개");
        qs.stream().sorted(Comparator.comparingInt(Q::tails).reversed().thenComparing(Q::id)).limit(5)
                .forEach(q -> System.out.printf("  %s 꼬리 %d개 · %s%n", q.id, q.tails, q.text.length() > 70 ? q.text.substring(0, 70) + "…" : q.text));
    }

    static void printIndex(List<Q> qs) {
        Map<String, List<Q>> byPart = qs.stream().collect(Collectors.groupingBy(Q::part, TreeMap::new, Collectors.toList()));
        for (var e : byPart.entrySet()) {
            System.out.printf("%n### %s (%d)%n%n", e.getKey().replace('_', ' '), e.getValue().size());
            for (Q q : e.getValue())
                System.out.printf("- [[%s|%s]]%s %s%n", q.file, q.id, q.star ? " ⭐" : "", q.text);
        }
    }
}
