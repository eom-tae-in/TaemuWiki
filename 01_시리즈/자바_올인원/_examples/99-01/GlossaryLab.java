import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 99-01 용어 사전 실습: 볼트의 모든 노트 머리(aliases)에서 용어를 모아 사전을 만들고, 볼트의 링크가 모두 이어지는지 점검해요.
 * 실행(볼트의 _examples/99-01에서): java -Dstdout.encoding=UTF-8 GlossaryLab.java
 *       사전 본문을 마크다운으로:    java -Dstdout.encoding=UTF-8 GlossaryLab.java --md
 * 한글 폴더 이름을 읽으므로 UTF-8 로캘이 필요해요(맥·대부분의 리눅스 기본. 아니면 LC_ALL=C.UTF-8). 파일은 읽기만 해요.
 */
public class GlossaryLab {
    record Note(String id, String file, String title, String subtitle, List<String> aliases) {}

    static final Pattern ID = Pattern.compile("^id: \"([^\"]+)\"", Pattern.MULTILINE);
    static final Pattern ALIASES = Pattern.compile("^aliases: \\[(.*)\\]$", Pattern.MULTILINE);
    static final Pattern H1 = Pattern.compile("^# (?:\\d\\d-\\d\\d\\. )?(.+)$", Pattern.MULTILINE);
    static final String CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
    static final String CHO_BASE = "ㄱㄱㄴㄷㄷㄹㅁㅂㅂㅅㅅㅇㅈㅈㅊㅋㅌㅍㅎ";       // 된소리는 예사소리 칸에

    public static void main(String[] args) throws IOException {
        Path vault = Path.of(args.length > 1 ? args[1] : "../..").toAbsolutePath().normalize();
        List<Note> notes = collect(vault);
        if (args.length > 0 && args[0].equals("--md")) { markdown(notes); return; }
        stats(notes);
        links(vault);
    }

    static List<Note> collect(Path vault) throws IOException {
        List<Note> out = new ArrayList<>();
        List<Path> parts;
        try (Stream<Path> s = Files.list(vault)) {
            parts = s.filter(Files::isDirectory).filter(p -> p.getFileName().toString().matches("\\d\\d_.*")).sorted().toList();
        }
        for (Path part : parts) {
            List<Path> mds;
            try (Stream<Path> s = Files.list(part)) { mds = s.filter(p -> p.toString().endsWith(".md")).sorted().toList(); }
            for (Path p : mds) {
                String text = Files.readString(p, StandardCharsets.UTF_8);
                Matcher id = ID.matcher(text);
                if (!id.find() || id.group(1).endsWith("-00")) continue;          // 지도 노트는 빼요
                Matcher h = H1.matcher(text);
                String h1 = h.find() ? h.group(1).strip() : "";
                String title = h1.contains(" — ") ? h1.substring(0, h1.indexOf(" — ")) : h1;
                String sub = h1.contains(" — ") ? h1.substring(h1.indexOf(" — ") + 3) : "";
                List<String> al = new ArrayList<>();
                Matcher a = ALIASES.matcher(text);
                if (a.find()) for (String t : a.group(1).split(",")) { String x = t.strip().replaceAll("^\"|\"$", ""); if (!x.isEmpty()) al.add(x); }
                out.add(new Note(id.group(1), p.getFileName().toString().replaceAll("\\.md$", ""), title, sub, al));
            }
        }
        return out;
    }

    /** 첫 글자로 칸 나누기: 한글은 초성, 영문은 대문자, 나머지는 '기호·숫자' */
    static String initial(String term) {
        String t = term.replaceAll("^[`@\"'(\\[.\\-#*_~]+", "");
        if (t.isEmpty()) return "기호·숫자";
        char c = t.charAt(0);
        if (c >= 0xAC00 && c <= 0xD7A3) return String.valueOf(CHO_BASE.charAt((c - 0xAC00) / 588));
        int jamo = CHO.indexOf(c);
        if (jamo >= 0) return String.valueOf(CHO_BASE.charAt(jamo));
        if (Character.isLetter(c) && c < 0x250) return String.valueOf(Character.toUpperCase(c)).replaceAll("[ÀÁÂÃÄÅ]", "A").replaceAll("[ÈÉÊË]", "E").replaceAll("[ÖÓ]", "O").replaceAll("[ÜÚ]", "U");
        return "기호·숫자";
    }

    static void stats(List<Note> notes) {
        Map<String, Set<String>> where = new LinkedHashMap<>();
        for (Note n : notes) for (String a : n.aliases) where.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(n.id);
        long total = notes.stream().mapToLong(n -> n.aliases.size()).sum();
        long multi = where.values().stream().filter(s -> s.size() > 1).count();
        List<Integer> sizes = notes.stream().map(n -> n.aliases.size()).sorted().toList();
        System.out.printf("① 노트 %d개(지도 제외)의 aliases: 용어 %,d개(겹친 것 포함 %,d개) · 두 노트 이상에 나오는 용어 %,d개(%d%%)%n",
                notes.size(), where.size(), total, multi, multi * 100 / where.size());
        System.out.printf("  노트당 용어 수: 최소 %d · 중앙값 %d · 최대 %d (%s) · aliases가 없는 노트 %d개%n",
                sizes.get(0), sizes.get(sizes.size() / 2), sizes.get(sizes.size() - 1),
                notes.stream().max(Comparator.comparingInt(n -> n.aliases.size())).map(Note::id).orElse("?"), notes.stream().filter(n -> n.aliases.isEmpty()).count());
        System.out.println("  가장 여러 노트에 나오는 용어: " + where.entrySet().stream().sorted((x, y) -> y.getValue().size() - x.getValue().size()).limit(8)
                .map(e -> e.getKey() + " " + e.getValue().size()).collect(Collectors.joining(" · ")));
        Map<String, Integer> byInitial = new TreeMap<>(Collator.getInstance(Locale.KOREAN));
        for (String t : where.keySet()) byInitial.merge(initial(t), 1, Integer::sum);
        System.out.println("  첫 글자별 용어 수: " + byInitial.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(" · ")));
        long hangul = where.keySet().stream().filter(t -> t.codePoints().anyMatch(c -> c >= 0xAC00 && c <= 0xD7A3)).count();
        System.out.printf("  한글이 들어간 용어 %,d개 · 영문·기호만인 용어 %,d개%n", hangul, where.size() - hangul);
    }

    static void links(Path vault) throws IOException {
        Set<String> stems = new HashSet<>(), assets = new HashSet<>(), outside = new HashSet<>();
        List<Path> mds = new ArrayList<>();
        try (Stream<Path> s = Files.walk(vault)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                String n = p.getFileName().toString();
                if (n.endsWith(".md")) { stems.add(n.substring(0, n.length() - 3)); mds.add(p); }
                else if (n.endsWith(".svg") || n.endsWith(".png")) assets.add(n);
            }
        }
        Path parent = vault.getParent();
        if (parent != null) {
            try (Stream<Path> s = Files.walk(parent, 3)) {
                s.filter(p -> p.toString().endsWith(".md") && !p.startsWith(vault)).forEach(p -> { String n = p.getFileName().toString(); outside.add(n.substring(0, n.length() - 3)); });
            } catch (IOException | RuntimeException e) { /* 볼트 밖을 못 읽어도 괜찮아요 */ }
        }
        Pattern link = Pattern.compile("(?<!!)\\[\\[([^\\]|#\\\\]+)"), embed = Pattern.compile("!\\[\\[([^\\]]+)\\]\\]");
        int total = 0, ok = 0, out = 0, emb = 0, embOk = 0;
        Map<String, Integer> broken = new TreeMap<>();
        for (Path p : mds) {
            String s = Files.readString(p, StandardCharsets.UTF_8).replaceAll("(?s)```.*?```", "").replaceAll("`[^`\\n]*`", "");
            Matcher m = link.matcher(s);
            while (m.find()) {
                total++;
                String t = m.group(1).strip();
                if (stems.contains(t)) ok++;
                else if (outside.contains(t)) out++;
                else broken.merge(t, 1, Integer::sum);
            }
            Matcher e = embed.matcher(s);
            while (e.find()) { emb++; if (assets.contains(e.group(1))) embOk++; }
        }
        System.out.printf("② 링크 점검: .md 파일 %,d개 · [[링크]] %,d개 중 볼트 안에서 찾음 %,d · 볼트 밖(옆 폴더)에서 찾음 %d · 못 찾음 %d · 그림 넣기 %d개 중 파일 있음 %d%n",
                mds.size(), total, ok, out, broken.values().stream().mapToInt(i -> i).sum(), emb, embOk);
        if (!broken.isEmpty()) System.out.println("  못 찾은 대상: " + broken);
    }

    /** 사전 본문: 노트마다 제목 + 앞쪽 용어 5개를 대표로, 첫 글자 칸별로 */
    static void markdown(List<Note> notes) {
        Collator ko = Collator.getInstance(Locale.KOREAN);
        Map<String, List<Note>> byTerm = new TreeMap<>(ko);
        for (Note n : notes) {
            Set<String> reps = new LinkedHashSet<>();
            reps.add(n.title);
            reps.addAll(n.aliases.subList(0, Math.min(5, n.aliases.size())));
            for (String r : reps) byTerm.computeIfAbsent(r, k -> new ArrayList<>()).add(n);
        }
        Map<String, List<String>> sections = new TreeMap<>(ko);
        for (var e : byTerm.entrySet()) {
            List<Note> ns = e.getValue();
            String line = ns.size() == 1
                    ? String.format("- **%s** → [[%s|%s]] %s%s", esc(e.getKey()), ns.get(0).file, ns.get(0).id, ns.get(0).title, ns.get(0).subtitle.isEmpty() ? "" : " — " + ns.get(0).subtitle)
                    : String.format("- **%s** → %s", esc(e.getKey()), ns.stream().map(n -> String.format("[[%s|%s]] %s", n.file, n.id, n.title)).collect(Collectors.joining(" · ")));
            sections.computeIfAbsent(initial(e.getKey()), k -> new ArrayList<>()).add(line);
        }
        List<String> order = new ArrayList<>(List.of("ㄱ", "ㄴ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅅ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"));
        for (char c = 'A'; c <= 'Z'; c++) order.add(String.valueOf(c));
        order.add("기호·숫자");
        for (String k : order) {
            List<String> lines = sections.get(k);
            if (lines == null) continue;
            System.out.printf("%n> [!note]- %s (%d)%n", k, lines.size());
            for (String l : lines) System.out.println("> " + l);
        }
    }

    static String esc(String s) { return s.replace("|", "\\|").replace("*", "\\*"); }
}
