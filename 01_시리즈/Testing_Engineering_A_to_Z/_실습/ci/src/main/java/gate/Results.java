package gate;

import org.w3c.dom.*;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** JUnit의 XML 보고서를 읽어 번호마다 무슨 일이 있었는지 정해요. */
public class Results {
    public enum Outcome { 통과, 회귀_실패, 환경_오류, 건너뜀, 미실행, 오래된_결과 }
    public record Case(String name, Outcome outcome, String message) {}

    // #region outcome
    /** 연결에서 막힌 것만 환경 오류예요. 처음 보는 예외는 제품을 먼저 의심해요. */
    static Outcome outcome(Element testcase) {
        if (has(testcase, "skipped")) return Outcome.건너뜀;
        if (!has(testcase, "failure") && !has(testcase, "error"))
            return Outcome.통과;
        String type = first(testcase, "failure", "error").getAttribute("type");
        boolean outside = type.startsWith("java.net.")
                || type.startsWith("org.testcontainers.");
        return outside ? Outcome.환경_오류 : Outcome.회귀_실패;
    }
    // #endregion

    /** 폴더 아래의 모든 XML. since보다 먼저 만든 보고서는 이번 결과가 아니에요. */
    public static List<Case> read(List<Path> folders, Instant since) throws Exception {
        var cases = new ArrayList<Case>();
        for (Path folder : folders) {
            if (!Files.isDirectory(folder)) continue;
            try (var files = Files.walk(folder)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".xml")).sorted().toList()) {
                    var suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile()).getDocumentElement();
                    boolean old = since != null && Instant.parse(utc(suite.getAttribute("timestamp"))).isBefore(since);
                    var list = suite.getElementsByTagName("testcase");
                    for (int i = 0; i < list.getLength(); i++) {
                        var e = (Element) list.item(i);
                        var bad = first(e, "failure", "error");
                        cases.add(new Case(e.getAttribute("name"), old ? Outcome.오래된_결과 : outcome(e), bad == null ? "" : bad.getAttribute("message").lines().findFirst().orElse("")));
                    }
                }
            }
        }
        return cases;
    }

    // #region required
    /** 있어야 할 번호를 하나씩 찾아요. 건수가 아니라 이름을 봐요. */
    public static Map<String, Case> required(List<String> ids, List<Case> ran) {
        var found = new LinkedHashMap<String, Case>();
        for (String id : ids) {
            var mine = ran.stream()
                    .filter(c -> c.name().startsWith(id + "_")).toList();
            var bad = mine.stream()
                    .filter(c -> c.outcome() != Outcome.통과).findFirst();
            found.put(id, mine.isEmpty() ? new Case(id, Outcome.미실행, "")
                    : bad.orElse(mine.getFirst()));
        }
        return found;
    }
    // #endregion

    private static String utc(String stamp) { return stamp.endsWith("Z") ? stamp : stamp + "Z"; }
    private static boolean has(Element e, String tag) { return e.getElementsByTagName(tag).getLength() > 0; }
    private static Element first(Element e, String... tags) {
        for (String t : tags) if (has(e, t)) return (Element) e.getElementsByTagName(t).item(0);
        return null;
    }
}
