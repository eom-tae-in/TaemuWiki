import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import org.adoptopenjdk.jitwatch.core.IJITListener;
import org.adoptopenjdk.jitwatch.model.JITEvent;
import org.adoptopenjdk.jitwatch.parser.hotspot.HotSpotLogParser;
import org.adoptopenjdk.jitwatch.report.AbstractReportBuilder;
import org.adoptopenjdk.jitwatch.report.Report;
import org.adoptopenjdk.jitwatch.report.comparator.ScoreComparator;
import org.adoptopenjdk.jitwatch.report.escapeanalysis.eliminatedallocation.EliminatedAllocationWalker;
import org.adoptopenjdk.jitwatch.report.suggestion.SuggestionWalker;

/** JITWatch의 분석 부분만 불러 화면 없이 결과를 글로 봐요. 쓰는 법: java -cp jitwatch.jar WatchReport.java 로그파일 [클래스 이름] */
public class WatchReport {
    public static void main(String[] a) throws Exception {
        String only = a.length > 1 ? a[1] : "";
        var parser = new HotSpotLogParser(new IJITListener() {
            public void handleJITEvent(JITEvent e) { }
            public void handleReadStart() { }
            public void handleReadComplete() { }
            public void handleLogEntry(String s) { }
            public void handleErrorEntry(String s) { }
        });
        parser.getConfig().setSourceLocations(List.of(new File(".").getAbsolutePath()));
        parser.getConfig().setClassLocations(List.of(new File("out").getAbsolutePath()));
        parser.processLogFile(new File(a[0]), (title, body) -> System.out.println("  읽기 오류: " + title + " " + body));
        print("고칠 곳 제안(Suggestions)", new SuggestionWalker(parser.getModel()), only);
        print("지운 할당(Eliminated Allocations)", new EliminatedAllocationWalker(parser.getModel()), only);
    }

    static void print(String title, AbstractReportBuilder b, String only) {
        List<Report> all = b.getReports(new ScoreComparator());
        var mine = all.stream().filter(r -> r.getCaller() != null && r.getCaller().getMetaClass().getFullyQualifiedName().startsWith(only)).toList();
        System.out.printf("%n[%s] 모두 %d건, %s 것 %d건 (같은 자리는 점수가 가장 높은 하나만)%n", title, all.size(), only.isEmpty() ? "전체" : only, mine.size());
        var seen = new HashSet<String>();
        for (Report r : mine) {
            String text = r.getText().strip().replaceAll("\\s*\\n\\s*", " / ");
            String place = r.getCaller().toStringUnqualifiedMethodName(false, false) + ", 바이트코드 " + r.getBytecodeOffset() + "번 · " + r.getType();
            var why = Pattern.compile("reason: '([^']*)'").matcher(text);
            if (seen.add(place + (why.find() ? why.group(1) : ""))) System.out.printf("  점수 %-6d %s%n      %s%n", r.getScore(), place, text);
        }
    }
}
