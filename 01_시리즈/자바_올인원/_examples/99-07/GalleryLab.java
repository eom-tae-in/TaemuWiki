import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * 99-07 애니메이션 갤러리 실습: 볼트의 모든 SVG 그림을 모아 애니메이션 가이드의 규격으로 점검하고,
 * 어느 노트에 들어 있는지·계획(가이드 9장)과 얼마나 맞는지 세요. --md를 주면 갤러리 본문을 찍어요.
 * 실행(볼트의 _examples/99-07에서): java -Dstdout.encoding=UTF-8 GalleryLab.java [--md]
 * 한글 폴더 이름을 읽으므로 UTF-8 로캘이 필요해요(맥·대부분의 리눅스 기본. 아니면 LC_ALL=C.UTF-8). 파일은 읽기만 해요.
 */
public class GalleryLab {
    /** 애니메이션 가이드 3장의 색 문법(선·채움 7쌍) + 글자 3색 + 카드·패널 4색 */
    static final Set<String> PALETTE = Set.of(
            "#2F6FEB", "#E7F0FF", "#E8590C", "#FFF0E6", "#7048E8", "#F3F0FF", "#2B8A3E", "#EBFBEE",
            "#F59F00", "#FFF3BF", "#E03131", "#FFF5F5", "#868E96", "#F1F3F5",
            "#1F2328", "#4B5563", "#6B7280", "#FBFAF7", "#E7E3DA", "#FFFFFF", "#D6D2C8");

    record Svg(String part, String name, long bytes, double vbW, double vbH, String title, boolean desc, boolean reduced,
               int keyframes, TreeSet<Double> durs, int scenes, int texts, int small, double minFont,
               Map<String, Integer> off, boolean script, boolean external, boolean card, Map<Double, Integer> sizes, String label) {
        boolean animated() { return keyframes > 0; }
        double loop() { return durs.isEmpty() ? 0 : durs.last(); }
        String id() { return name.substring(0, 5); }
    }

    record Note(String id, String file, String title, Path path) {}

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");          // PNG 크기를 읽을 때 창을 띄우지 않아요
        boolean md = List.of(args).contains("--md");
        String vaultArg = Stream.of(args).filter(a -> !a.startsWith("--")).findFirst().orElse("../..");
        Path vault = Path.of(vaultArg).toAbsolutePath().normalize();

        // ── 노트와 지도 ──
        Map<String, Note> notes = new TreeMap<>();
        Map<String, String> partName = new TreeMap<>();
        Set<String> mapAnim = new TreeSet<>(), mapParts = new TreeSet<>();
        List<Path> mds;
        try (Stream<Path> s = Files.walk(vault)) {
            mds = s.filter(p -> p.toString().endsWith(".md") && !p.toString().contains("/_examples/")).sorted().toList();
        }
        for (Path p : mds) {
            String dir = p.getParent().getFileName().toString(), file = p.getFileName().toString();
            if (!dir.matches("\\d\\d_.*") || !file.matches("\\d\\d-\\d\\d_.*")) continue;
            String text = Files.readString(p, StandardCharsets.UTF_8);
            Matcher t = Pattern.compile("(?m)^title:\\s*(.+)$").matcher(text);
            String title = t.find() ? t.group(1).strip() : file;
            String stem = file.substring(0, file.length() - 3);
            notes.put(file.substring(0, 5), new Note(file.substring(0, 5), stem, title, p));
            partName.put(dir.substring(0, 2), dir.substring(3).replace('_', ' '));
            if (file.substring(3, 5).equals("00")) {
                mapParts.add(dir.substring(0, 2));
                for (String line : text.split("\n")) {            // 지도 표: | `ID` | [[파일\|제목]] | 설명 | ⭐🎬🔬 | 상태 |
                    if (!line.startsWith("| `")) continue;
                    String[] c = line.replace("\\|", "¦").split("\\|");
                    if (c.length > 4 && c[4].contains("🎬")) mapAnim.add(c[1].replace("`", "").strip());
                }
            }
        }

        // ── SVG 읽기 ──
        List<Svg> svgs = new ArrayList<>();
        List<Path> others = new ArrayList<>();
        DocumentBuilder db = secureBuilder();
        try (Stream<Path> s = Files.walk(vault, 3)) {
            for (Path p : s.filter(p -> p.getParent() != null && p.getParent().getFileName().toString().equals("assets")
                    && p.getParent().getParent().getFileName().toString().matches("\\d\\d_.*")).sorted().toList()) {
                String part = p.getParent().getParent().getFileName().toString().substring(0, 2);
                if (p.toString().endsWith(".svg")) svgs.add(read(db, part, p));
                else others.add(p);
            }
        }

        // ── 노트에 넣은 곳(![[그림]])과 장면 해설 ──
        Pattern embed = Pattern.compile("!\\[\\[([^\\]|#]+\\.(?:svg|png|jpg|gif))(?:\\|[^\\]]*)?\\]\\]");
        Map<String, Set<String>> usedBy = new TreeMap<>();
        Map<String, Integer> narrated = new TreeMap<>();      // 그림 바로 아래 "🎬 장면 해설"의 ①②… 줄 수
        for (Path p : mds) {
            String file = p.getFileName().toString();
            if (!file.matches("\\d\\d-\\d\\d_.*") || file.startsWith("99-07")) continue;
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            boolean code = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith("```")) code = !code;
                if (code) continue;
                Matcher m = embed.matcher(lines.get(i));
                while (m.find()) {
                    usedBy.computeIfAbsent(m.group(1), k -> new TreeSet<>()).add(file.substring(0, 5));
                    int j = i + 1;
                    while (j < lines.size() && lines.get(j).isBlank()) j++;
                    if (j < lines.size() && lines.get(j).contains("🎬 장면 해설")) {
                        Set<Integer> nums = new TreeSet<>();          // 해설에 나온 ①…⑳ (한 줄에 여럿 있어도 따로 세요)
                        for (int k = j + 1; k < lines.size() && lines.get(k).startsWith(">"); k++)
                            lines.get(k).chars().filter(ch -> ch >= 0x2460 && ch <= 0x2473).forEach(nums::add);
                        narrated.merge(m.group(1), nums.size(), Math::max);
                    }
                }
            }
        }

        // ── 계획: 애니메이션 가이드 9장의 표 ──
        List<String[]> plan = new ArrayList<>();               // {노트 ID, 계획한 파일 이름} — 한 노트에 둘일 수도 있어요
        Set<String> trophy = new TreeSet<>();
        Path guide = vault.resolve("_설계문서/애니메이션_가이드.md");
        if (Files.exists(guide)) {
            Matcher m = Pattern.compile("(?m)^\\| (\\d\\d-\\d\\d) \\| `([^`]+\\.svg)`( 🏆)?").matcher(Files.readString(guide, StandardCharsets.UTF_8));
            while (m.find()) { plan.add(new String[]{m.group(1), m.group(2)}); if (m.group(3) != null) trophy.add(m.group(1)); }
        }

        if (md) { markdown(svgs, others, notes, partName, usedBy, trophy); return; }
        report(svgs, others, notes, mapParts, mapAnim, usedBy, narrated, plan, trophy);
        parserCheck(db);
    }

    /** ⑥ 문서 안에서 정의한 엔티티(무해한 글자 치환) 하나로 두 파서의 차이를 보여 줘요. 외부 파일은 건드리지 않아요. */
    static void parserCheck(DocumentBuilder secure) throws Exception {
        String doc = "<?xml version=\"1.0\"?><!DOCTYPE svg [<!ENTITY who \"공장\">]><svg xmlns=\"http://www.w3.org/2000/svg\"><text>&who;</text></svg>";
        java.util.function.Supplier<java.io.InputStream> in = () -> new java.io.ByteArrayInputStream(doc.getBytes(StandardCharsets.UTF_8));
        String plain = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in.get()).getDocumentElement().getTextContent();
        String safe;
        try { safe = "펼침 → " + secure.parse(in.get()).getDocumentElement().getTextContent(); }
        catch (org.xml.sax.SAXParseException e) { safe = "거부 → " + e.getClass().getSimpleName() + ": " + e.getMessage(); }
        System.out.println("⑥ 파서 설정: 기본 파서는 문서 안의 <!ENTITY>를 펼쳐요 → \"" + plain + "\" · 이 실습의 파서(DOCTYPE 금지)는 " + safe);
    }

    // ───────────── XML: 외부 엔티티·DTD를 막은 파서 ─────────────
    static DocumentBuilder secureBuilder() throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);   // <!DOCTYPE>가 있으면 거부(XXE 차단)
        f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        f.setXIncludeAware(false);
        f.setExpandEntityReferences(false);
        DocumentBuilder b = f.newDocumentBuilder();
        b.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());   // 오류를 표준 오류에 찍지 않고 예외로만 알려요
        return b;
    }

    static final Pattern DUR = Pattern.compile("animation:\\s*[\\w-]+\\s+([\\d.]+)s");
    static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}\\b");

    static Svg read(DocumentBuilder db, String part, Path p) throws Exception {
        String raw = Files.readString(p, StandardCharsets.UTF_8);
        Element root = db.parse(p.toFile()).getDocumentElement();
        String[] vb = root.getAttribute("viewBox").trim().split("[\\s,]+");
        double w = vb.length == 4 ? Double.parseDouble(vb[2]) : 0, h = vb.length == 4 ? Double.parseDouble(vb[3]) : 0;
        String title = null; boolean desc = false;
        for (Node c = root.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof Element e && e.getLocalName().equals("title")) title = e.getTextContent().strip();
            if (c instanceof Element e && e.getLocalName().equals("desc")) desc = true;
        }
        StringBuilder style = new StringBuilder();
        for (Element e : all(root, x -> x.getLocalName().equals("style"))) style.append(e.getTextContent());
        String css = style.toString();
        int keyframes = (int) Pattern.compile("@keyframes").matcher(css).results().count();
        TreeSet<Double> durs = DUR.matcher(css).results().map(r -> Double.parseDouble(r.group(1))).collect(Collectors.toCollection(TreeSet::new));
        // 글자: font-size는 부모에서 물려받아요. 800 폭 기준으로 환산해 12 미만을 세요
        double scale = w > 0 ? 800 / w : 1;
        double[] min = {Double.MAX_VALUE}; int[] cnt = {0, 0};
        Set<Integer> scenes = new TreeSet<>();
        Map<Double, Integer> sizes = new TreeMap<>();
        String[] firstText = {null};
        walk(root, 16, (e, fs) -> {
            String own = ownText(e);
            if (own.isBlank()) return;
            if (firstText[0] == null) firstText[0] = own.strip();
            double eff = fs * scale;
            cnt[0]++;
            sizes.merge(Math.round(eff * 10) / 10.0, 1, Integer::sum);
            if (eff < 12 - 1e-9) cnt[1]++;
            min[0] = Math.min(min[0], eff);
            String y = e.getAttribute("y");
            char c0 = own.strip().charAt(0);
            if (c0 >= '①' && c0 <= '⑳' && !y.isEmpty() && Double.parseDouble(y) >= h - 60) scenes.add(c0 - '①' + 1);
        });
        Map<String, Integer> off = new TreeMap<>();
        HEX.matcher(raw).results().map(r -> r.group().toUpperCase()).filter(c -> !PALETTE.contains(c)).forEach(c -> off.merge(c, 1, Integer::sum));
        boolean script = !all(root, x -> x.getLocalName().equals("script") || x.getLocalName().equals("foreignObject")).isEmpty()
                || !all(root, x -> { var a = x.getAttributes(); for (int i = 0; i < a.getLength(); i++) if (a.item(i).getNodeName().startsWith("on")) return true; return false; }).isEmpty();
        boolean external = Pattern.compile("(?:href|src)=\"(?:https?:|//|file:)").matcher(raw).find() || css.contains("@import") || css.contains("url(http");
        Element first = null;
        for (Node c = root.getFirstChild(); c != null && first == null; c = c.getNextSibling())
            if (c instanceof Element e && Set.of("rect", "g", "path", "circle", "text").contains(e.getLocalName())) first = e;
        boolean card = first != null && first.getLocalName().equals("rect") && first.getAttribute("fill").equalsIgnoreCase("#FBFAF7");
        return new Svg(part, p.getFileName().toString(), Files.size(p), w, h, title, desc, css.contains("prefers-reduced-motion"),
                keyframes, durs, scenes.size(), cnt[0], cnt[1], min[0] == Double.MAX_VALUE ? 0 : min[0], off, script, external, card, sizes,
                title != null ? title : firstText[0] != null ? firstText[0] : p.getFileName().toString());
    }

    interface Visit { void at(Element e, double fontSize); }

    static void walk(Element e, double inherited, Visit v) {
        double fs = inherited;
        String a = e.getAttribute("font-size").replace("px", "").strip();
        if (!a.isEmpty()) fs = Double.parseDouble(a);
        if (e.getLocalName().equals("text") || e.getLocalName().equals("tspan")) v.at(e, fs);
        for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) if (c instanceof Element ce) walk(ce, fs, v);
    }

    static String ownText(Element e) {
        StringBuilder sb = new StringBuilder();
        for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) if (c.getNodeType() == Node.TEXT_NODE) sb.append(c.getNodeValue());
        return sb.toString();
    }

    static List<Element> all(Element root, Predicate<Element> ok) {
        List<Element> out = new ArrayList<>();
        Node n = root;
        java.util.ArrayDeque<Node> st = new java.util.ArrayDeque<>(List.of(n));
        while (!st.isEmpty()) {
            Node x = st.pop();
            if (x instanceof Element e && ok.test(e)) out.add(e);
            for (Node c = x.getLastChild(); c != null; c = c.getPreviousSibling()) st.push(c);
        }
        return out;
    }

    // ───────────── 보고 ─────────────
    static void report(List<Svg> svgs, List<Path> others, Map<String, Note> notes, Set<String> mapParts, Set<String> mapAnim,
                       Map<String, Set<String>> usedBy, Map<String, Integer> narrated, List<String[]> plan, Set<String> trophy) {
        List<Svg> anim = svgs.stream().filter(Svg::animated).toList();
        List<Svg> still = svgs.stream().filter(s -> !s.animated()).toList();
        long total = svgs.stream().mapToLong(Svg::bytes).sum();
        System.out.printf("① SVG %d개(움직이는 그림 %d개 · 정지 그림 %d개: %s) · 다른 그림 %d개(%s) · SVG 합계 %,d KB%n",
                svgs.size(), anim.size(), still.size(), still.stream().map(Svg::name).collect(Collectors.joining(", ")),
                others.size(), others.stream().map(p -> p.getFileName().toString()).collect(Collectors.joining(", ")), Math.round(total / 1024.0));
        Map<String, Long> byPart = anim.stream().collect(Collectors.groupingBy(Svg::part, TreeMap::new, Collectors.counting()));
        System.out.println("  파트별 움직이는 그림: " + byPart.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(" · "))
                + " (파트 " + byPart.size() + "개)");

        System.out.println("② 가이드 규격 점검 — 움직이는 그림 " + anim.size() + "개 기준(통과/전체, 안 맞는 그림)");
        check(anim, "<title>·<desc>가 있다", s -> s.title() != null && s.desc());
        check(anim, "prefers-reduced-motion 처리", Svg::reduced);
        check(anim, "JavaScript·foreignObject·on* 속성 없음", s -> !s.script());
        check(anim, "외부 파일·URL을 불러오지 않음", s -> !s.external());
        check(anim, "viewBox 800 × 400~560", s -> s.vbW() == 800 && s.vbH() >= 400 && s.vbH() <= 560);
        check(anim, "카드 배경(#FBFAF7)을 직접 칠함", Svg::card);
        check(anim, "60KB 이하", s -> s.bytes() <= 60 * 1024);
        check(anim, "한 바퀴 길이가 하나로 같음", s -> s.durs().size() == 1);
        check(anim, "한 바퀴 10~22초", s -> s.loop() >= 10 && s.loop() <= 22);
        check(anim, "장면 3~7개(자막 ①…)", s -> s.scenes() >= 3 && s.scenes() <= 7);
        check(anim, "글자가 모두 12px 이상", s -> s.small() == 0);
        check(anim, "색 문법 팔레트만 사용", s -> s.off().isEmpty());

        System.out.println("③ 숫자로");
        System.out.printf("  크기: 중앙값 %.1f KB · 가장 큰 그림 %s · 가장 작은 그림 %s%n", median(anim.stream().mapToDouble(s -> s.bytes() / 1024.0).toArray()),
                anim.stream().max(Comparator.comparingLong(Svg::bytes)).map(s -> s.name() + " " + Math.round(s.bytes() / 1024.0) + " KB").orElse("-"),
                anim.stream().min(Comparator.comparingLong(Svg::bytes)).map(s -> s.name() + " " + Math.round(s.bytes() / 1024.0) + " KB").orElse("-"));
        System.out.printf("  한 바퀴: 중앙값 %.1f초 · 가장 짧은 %.1f초 · 가장 긴 %.1f초(%s) · 22초 넘는 그림 %d개%n",
                median(anim.stream().mapToDouble(Svg::loop).toArray()), anim.stream().mapToDouble(Svg::loop).min().orElse(0),
                anim.stream().mapToDouble(Svg::loop).max().orElse(0), anim.stream().max(Comparator.comparingDouble(Svg::loop)).map(Svg::name).orElse("-"),
                anim.stream().filter(s -> s.loop() > 22).count());
        System.out.println("  장면 수 분포: " + anim.stream().collect(Collectors.groupingBy(Svg::scenes, TreeMap::new, Collectors.counting()))
                .entrySet().stream().map(e -> e.getKey() + "장면 " + e.getValue()).collect(Collectors.joining(" · "))
                + " · 움직이는 요소(@keyframes) 합계 " + anim.stream().mapToInt(Svg::keyframes).sum() + "개");
        int texts = anim.stream().mapToInt(Svg::texts).sum(), small = anim.stream().mapToInt(Svg::small).sum();
        System.out.printf("  글자 조각 %,d개 중 12px 미만 %,d개(%.0f%%) · 가장 작은 글자 %.1fpx · 12px 미만이 있는 그림 %d개%n", texts, small, 100.0 * small / texts,
                anim.stream().mapToDouble(Svg::minFont).min().orElse(0), anim.stream().filter(s -> s.small() > 0).count());
        Map<Double, Integer> sz = new TreeMap<>();
        for (Svg s : anim) s.sizes().forEach((k, v) -> sz.merge(k, v, Integer::sum));
        System.out.println("  많이 쓴 글자 크기(px 조각 수): " + sz.entrySet().stream().sorted(Map.Entry.<Double, Integer>comparingByValue().reversed()).limit(8)
                .map(e -> trim(e.getKey()) + " " + String.format("%,d", e.getValue())).collect(Collectors.joining(" · "))
                + " · 12px 미만 중 10px 미만 " + String.format("%,d", sz.entrySet().stream().filter(e -> e.getKey() < 10).mapToInt(Map.Entry::getValue).sum()) + "개");
        Map<String, Integer> offAll = new TreeMap<>(); Map<String, Integer> offFiles = new TreeMap<>();
        for (Svg s : anim) s.off().forEach((c, n) -> { offAll.merge(c, n, Integer::sum); offFiles.merge(c, 1, Integer::sum); });
        System.out.println("  팔레트 밖 색 " + offAll.size() + "가지 · 많이 쓴 것(번/그림 수): " + offAll.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(6).map(e -> e.getKey() + " " + e.getValue() + "/" + offFiles.get(e.getKey()))
                .collect(Collectors.joining(" · ")));

        System.out.println("④ 노트와의 연결");
        Set<String> names = svgs.stream().map(Svg::name).collect(Collectors.toSet());
        long embeds = usedBy.values().stream().mapToLong(Set::size).sum();
        Set<String> notesWith = usedBy.entrySet().stream().filter(e -> names.contains(e.getKey())).flatMap(e -> e.getValue().stream()).collect(Collectors.toCollection(TreeSet::new));
        System.out.printf("  그림 넣기 %d곳(노트 %d개) · 넣은 곳이 없는 SVG: %s · 파일이 없는 넣기: %s%n", embeds, notesWith.size(),
                orNone(svgs.stream().map(Svg::name).filter(n -> !usedBy.containsKey(n)).toList()),
                orNone(usedBy.keySet().stream().filter(n -> n.endsWith(".svg") && !names.contains(n)).toList()));
        Set<String> animNotes = new TreeSet<>();
        for (Svg s : anim) animNotes.addAll(usedBy.getOrDefault(s.name(), Set.of()));
        List<String> noMap = animNotes.stream().filter(i -> !mapParts.contains(i.substring(0, 2))).toList();
        System.out.printf("  움직이는 그림이 들어간 노트 %d개 · 파트 지도에 🎬 표시한 노트 %d개 · 표시만 있는 노트: %s · 그림만 있는 노트: %s%s%n",
                animNotes.size(), mapAnim.size(), orNone(mapAnim.stream().filter(i -> !animNotes.contains(i)).toList()),
                orNone(animNotes.stream().filter(i -> !mapAnim.contains(i) && mapParts.contains(i.substring(0, 2))).toList()),
                noMap.isEmpty() ? "" : " (지도가 없는 파트라 뺀 노트: " + String.join(", ", noMap) + ")");
        Map<String, Long> twice = anim.stream().flatMap(s -> usedBy.getOrDefault(s.name(), Set.of()).stream())
                .collect(Collectors.groupingBy(i -> i, TreeMap::new, Collectors.counting()));
        System.out.println("  움직이는 그림이 둘 이상인 노트: " + orNone(twice.entrySet().stream().filter(e -> e.getValue() > 1).map(e -> e.getKey() + " " + e.getValue() + "개").toList()));
        long withNarr = anim.stream().filter(s -> narrated.containsKey(s.name())).count();
        List<String> mismatch = anim.stream().filter(s -> narrated.containsKey(s.name()) && narrated.get(s.name()) != s.scenes())
                .map(s -> s.name() + "(" + s.scenes() + "↔" + narrated.get(s.name()) + ")").toList();
        System.out.printf("  바로 아래에 🎬 장면 해설이 있는 그림 %d/%d개 · 그중 그림의 장면 수와 해설의 ①… 번호 수가 같은 그림 %d개 · 다른 그림: %s%n",
                withNarr, anim.size(), withNarr - mismatch.size(), orNone(mismatch));

        System.out.println("⑤ 계획(애니메이션 가이드 9장)과 비교");
        Set<String> made = anim.stream().map(Svg::id).collect(Collectors.toCollection(TreeSet::new));
        Set<String> planIds = plan.stream().map(a -> a[0]).collect(Collectors.toCollection(TreeSet::new));
        long same = plan.stream().filter(a -> names.contains(a[1])).count();
        Set<String> planNames = plan.stream().map(a -> a[1]).collect(Collectors.toSet());
        List<String> renamed = anim.stream().map(Svg::name).filter(n -> !planNames.contains(n)).map(n -> plan.stream().filter(a -> a[0].equals(n.substring(0, 5)) && !names.contains(a[1]))
                .map(a -> a[1].substring(6).replace(".svg", "")).collect(Collectors.joining("+")) + "→" + n.substring(6).replace(".svg", "")).toList();
        Map<String, Long> planCnt = plan.stream().collect(Collectors.groupingBy(a -> a[0], TreeMap::new, Collectors.counting()));
        Map<String, Long> madeCnt = anim.stream().collect(Collectors.groupingBy(Svg::id, TreeMap::new, Collectors.counting()));
        List<String> diff = planCnt.entrySet().stream().filter(e -> !e.getValue().equals(madeCnt.getOrDefault(e.getKey(), 0L)))
                .map(e -> e.getKey() + "(계획 " + e.getValue() + " → " + madeCnt.getOrDefault(e.getKey(), 0L) + ")").toList();
        List<String> missing = planIds.stream().filter(i -> !made.contains(i)).toList();
        List<String> extra = made.stream().filter(i -> !planIds.contains(i)).toList();
        System.out.printf("  계획 %d개(노트 %d개, 🏆 대표작 %d개) → 만든 그림 %d개 · 계획한 파일 이름 그대로 %d개 · 이름이 바뀐 그림 %d개%n",
                plan.size(), planIds.size(), trophy.size(), anim.size(), same, renamed.size());
        System.out.printf("  계획에 있는데 그림이 없는 노트 %d개%s · 계획에 없던 그림의 노트 %d개%s · 계획과 그림 수가 다른 노트: %s%n",
                missing.size(), missing.isEmpty() ? "" : " " + missing, extra.size(), extra.isEmpty() ? "" : " " + extra, orNone(diff));
        System.out.println("  이름이 바뀐 예(계획 → 실제): " + renamed.stream().filter(r -> !r.startsWith("→")).limit(6).collect(Collectors.joining(" · ")));
        System.out.printf("  🏆 대표작 %d개 중 그림이 있는 것 %d개%n", trophy.size(), trophy.stream().filter(made::contains).count());
    }

    static void check(List<Svg> list, String rule, Predicate<Svg> ok) {
        List<String> bad = list.stream().filter(ok.negate()).map(Svg::name).toList();
        System.out.printf("  · %s: %d/%d%s%n", rule, list.size() - bad.size(), list.size(),
                bad.isEmpty() ? "" : "  ← " + bad.stream().limit(5).collect(Collectors.joining(", ")) + (bad.size() > 5 ? " 외 " + (bad.size() - 5) + "개" : ""));
    }

    static String orNone(List<String> l) { return l.isEmpty() ? "없음" : String.join(", ", l); }

    static double median(double[] a) {
        double[] b = a.clone(); java.util.Arrays.sort(b);
        return b.length == 0 ? 0 : b.length % 2 == 1 ? b[b.length / 2] : (b[b.length / 2 - 1] + b[b.length / 2]) / 2;
    }

    // ───────────── --md: 갤러리 본문 ─────────────
    static void markdown(List<Svg> svgs, List<Path> others, Map<String, Note> notes, Map<String, String> partName,
                         Map<String, Set<String>> usedBy, Set<String> trophy) throws IOException {
        Map<String, List<Svg>> byPart = svgs.stream().filter(Svg::animated).collect(Collectors.groupingBy(Svg::part, TreeMap::new, Collectors.toList()));
        for (var e : byPart.entrySet()) {
            List<Svg> list = e.getValue();
            System.out.printf("> [!example]- 🎬 %s %s — %d개%n", e.getKey(), partName.getOrDefault(e.getKey(), ""), list.size());
            for (int i = 0; i < list.size(); i++) {
                Svg s = list.get(i);
                System.out.printf("> **%s**%s%n> %s · %d장면 · %s초 · %d KB%n>%n> ![[%s]]%n", s.label(), trophy.contains(s.id()) ? " 🏆" : "",
                        link(notes, usedBy, s.name(), s.id()), s.scenes(), trim(s.loop()), Math.round(s.bytes() / 1024.0), s.name());
                if (i < list.size() - 1) System.out.println(">");
            }
            System.out.println();
        }
        List<String[]> still = new ArrayList<>();                 // 이름, 설명, 노트 링크, 크기
        for (Svg s : svgs) if (!s.animated()) still.add(new String[]{s.name(), s.label(), link(notes, usedBy, s.name(), s.id()), Math.round(s.bytes() / 1024.0) + " KB"});
        for (Path p : others) {
            String n = p.getFileName().toString();
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(p.toFile());   // 크기만 읽어요(화면 없이도 돼요)
            String kind = n.substring(n.lastIndexOf('.') + 1).toUpperCase() + (img == null ? "" : " " + img.getWidth() + "×" + img.getHeight());
            still.add(new String[]{n, kind + " — 실습 프로그램이 그린 결과를 그대로 저장한 그림", link(notes, usedBy, n, n.substring(0, 5)), Math.round(Files.size(p) / 1024.0) + " KB"});
        }
        still.sort(Comparator.comparing(a -> a[0]));
        System.out.printf("> [!example]- 🖼️ 정지 그림 — %d개%n", still.size());
        for (int i = 0; i < still.size(); i++) {
            String[] a = still.get(i);
            System.out.printf("> **%s**%n> %s · 정지 그림 · %s%n>%n> ![[%s]]%n", a[1], a[2], a[3], a[0]);
            if (i < still.size() - 1) System.out.println(">");
        }
    }

    static String link(Map<String, Note> notes, Map<String, Set<String>> usedBy, String file, String id) {
        String home = usedBy.getOrDefault(file, Set.of(id)).iterator().next();
        Note n = notes.get(home);
        return n == null ? home : "[[" + n.file() + "|" + n.id() + " " + n.title() + "]]";
    }

    static String trim(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }
}
