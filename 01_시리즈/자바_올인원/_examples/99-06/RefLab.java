import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 99-06 참고 자료 실습: 볼트의 노트들이 근거로 무엇을 인용했는지 세요(URL, JEP, JLS·JVMS 절, JSR).
 * 실행(볼트의 _examples/99-06에서): java -Dstdout.encoding=UTF-8 RefLab.java
 * 한글 폴더 이름을 읽으므로 UTF-8 로캘이 필요해요(맥·대부분의 리눅스 기본. 아니면 LC_ALL=C.UTF-8). 파일은 읽기만 해요.
 */
public class RefLab {
    public static void main(String[] args) throws IOException {
        Path vault = Path.of(args.length > 0 ? args[0] : "../..").toAbsolutePath().normalize();
        List<Path> notes;
        try (Stream<Path> s = Files.walk(vault)) {
            notes = s.filter(p -> p.toString().endsWith(".md") && p.getParent().getFileName().toString().matches("\\d\\d_.*")
                    && !p.getFileName().toString().matches("\\d\\d-00_.*")).sorted().toList();
        }
        Pattern url = Pattern.compile("https?://[^\\s)\\]>\"'`·,]+");
        Pattern jep = Pattern.compile("JEP\\s?(\\d{1,3})\\b");
        Pattern jls = Pattern.compile("JLS[^§\\n]{0,20}§\\s?(\\d+(?:\\.\\d+)*)");
        Pattern jvms = Pattern.compile("JVMS[^§\\n]{0,20}§\\s?(\\d+(?:\\.\\d+)*)");
        Pattern jsr = Pattern.compile("JSR\\s?(\\d{1,3})\\b");
        Map<String, Integer> hosts = new TreeMap<>(), jeps = new HashMap<>(), jlsS = new HashMap<>(), jvmsS = new HashMap<>(), jsrs = new HashMap<>();
        Map<String, Set<String>> jepNotes = new HashMap<>();
        Set<String> urls = new HashSet<>();
        int urlTotal = 0, refSections = 0;
        for (Path p : notes) {
            String raw = Files.readString(p, StandardCharsets.UTF_8);
            String s = raw.replaceAll("(?s)```.*?```", "").replaceAll("`[^`\\n]*`", "");   // 코드 안의 예시 URL은 빼요
            String id = p.getFileName().toString().substring(0, 5);
            if (raw.contains("### 🔗 근거")) refSections++;
            Matcher m = url.matcher(s);
            while (m.find()) {
                String u = m.group().replaceAll("[.;:]+$", "");
                urlTotal++;
                urls.add(u);
                try { String h = URI.create(u).getHost(); if (h != null && !h.matches("(.*\\.)?example\\.(com|org)|localhost|127\\.0\\.0\\.1")) hosts.merge(h.replaceFirst("^www\\.", ""), 1, Integer::sum); } catch (IllegalArgumentException e) { /* 깨진 URL은 세지 않아요 */ }
            }
            m = jep.matcher(s);
            while (m.find()) { jeps.merge(m.group(1), 1, Integer::sum); jepNotes.computeIfAbsent(m.group(1), k -> new HashSet<>()).add(id); }
            m = jls.matcher(s);
            while (m.find()) jlsS.merge(m.group(1).replaceAll("\\.$", ""), 1, Integer::sum);
            m = jvms.matcher(s);
            while (m.find()) jvmsS.merge(m.group(1).replaceAll("\\.$", ""), 1, Integer::sum);
            m = jsr.matcher(s);
            while (m.find()) jsrs.merge(m.group(1), 1, Integer::sum);
        }
        System.out.printf("① 노트 %d개(지도 제외) · 🔗 근거 절이 있는 노트 %d개%n", notes.size(), refSections);
        System.out.printf("② URL %,d번 인용 · 서로 다른 URL %,d개 · 서로 다른 사이트 %d개%n", urlTotal, urls.size(), hosts.size());
        System.out.println("  많이 인용한 사이트: " + top(hosts, 12));
        System.out.printf("③ JEP 언급 %,d번 · 서로 다른 JEP %d개 · 가장 많이 언급된 JEP(언급 수/노트 수): %s%n", sum(jeps), jeps.size(),
                jeps.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(15)
                        .map(e -> "JEP " + e.getKey() + " " + e.getValue() + "/" + jepNotes.get(e.getKey()).size()).collect(Collectors.joining(" · ")));
        System.out.printf("④ JLS § %d번(서로 다른 절 %d개) · 많이 인용한 절: %s%n", sum(jlsS), jlsS.size(), top(jlsS, 8));
        System.out.printf("  JVMS § %d번(서로 다른 절 %d개) · 많이 인용한 절: %s%n", sum(jvmsS), jvmsS.size(), top(jvmsS, 8));
        System.out.printf("⑤ JSR %d번(서로 다른 JSR %d개) · 많이 인용한 JSR: %s%n", sum(jsrs), jsrs.size(), top(jsrs, 10));
    }

    static int sum(Map<String, Integer> m) { return m.values().stream().mapToInt(i -> i).sum(); }

    static String top(Map<String, Integer> m, int k) {
        return m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(k)
                .map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(" · "));
    }
}
