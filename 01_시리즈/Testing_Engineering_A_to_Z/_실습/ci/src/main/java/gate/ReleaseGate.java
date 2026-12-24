package gate;

import gate.Results.*;

import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** 모은 증거를 읽고 다음 단계로 가도 되는지 정해요. 한 가지라도 걸리면 멈추고, 걸린 까닭을 모두 적어요. */
public class ReleaseGate {
    public record Decision(List<String> reasons) {
        public boolean go() { return reasons.isEmpty(); }
        @Override public String toString() { return (go() ? "진행" : "보류") + reasons.stream().map(r -> "\n  - " + r).reduce("", String::concat); }
    }

    // #region decide
    public static Decision decide(Path evidence) throws Exception {
        var reasons = new ArrayList<String>();
        reasons.addAll(http(evidence.resolve("http.csv")));
        reasons.addAll(ledger(evidence.resolve("due.csv"),
                evidence.resolve("grants.csv")));
        reasons.addAll(tests(evidence.resolve("required.txt"),
                evidence.resolve("tests")));
        reasons.addAll(firstFailures(evidence.resolve("first-failures.txt")));
        reasons.addAll(seeded(evidence.resolve("seeded-defects.csv")));
        reasons.addAll(lines(evidence.resolve("open-risks.txt")).stream()
                .map(r -> "남은 중대 위험: " + r).toList());
        return new Decision(reasons);
    }
    // #endregion

    // #region http
    static List<String> http(Path csv) throws Exception {
        if (!Files.exists(csv)) return List.of("증거 없음: HTTP 결과");
        var times = new ArrayList<Integer>(); int mismatch = 0, server = 0;
        for (var row : rows(csv)) for (int i = 0; i < number(row, 0); i++) {
            times.add(number(row, 1));
            if (number(row, 2) != number(row, 3)) mismatch++;
            if (number(row, 3) >= 500) server++;
        }
        Collections.sort(times);
        int p95 = times.get((int) Math.ceil(.95 * times.size()) - 1);
        var reasons = new ArrayList<String>();
        if (p95 > 250) reasons.add("p95 " + p95 + "ms가 250ms를 넘음");
        if (mismatch > 0) reasons.add("예상과 다른 응답 " + mismatch + "건");
        if (server > .01 * times.size()) reasons.add("5xx " + 100.0 * server / times.size() + "%가 1%를 넘음");
        return reasons;
    }
    // #endregion

    static List<String> ledger(Path due, Path grants) throws Exception {
        if (!Files.exists(due) || !Files.exists(grants)) return List.of("증거 없음: 지급 자료");
        try (var db = DriverManager.getConnection("jdbc:h2:mem:")) {
            Reconcile.createTables(db);
            insert(db, "INSERT INTO reward_due VALUES (?,?,?,?)", due); insert(db, "INSERT INTO grant_import VALUES (?,?,?,?,?)", grants);
            return Reconcile.find(db).stream().map(f -> "지급 대사: " + f).toList();
        }
    }
    static void insert(Connection db, String sql, Path csv) throws Exception {
        try (var s = db.prepareStatement(sql)) { for (var row : rows(csv)) { for (int i = 0; i < row.length; i++) s.setString(i + 1, row[i]); s.executeUpdate(); } }
    }

    static List<String> tests(Path required, Path folder) throws Exception {
        var ids = lines(required).stream().map(l -> l.split("\\s")[0]).toList();
        if (ids.isEmpty()) return List.of("증거 없음: 필수 테스트 목록");
        return Results.required(ids, Results.read(List.of(folder), null)).entrySet().stream().filter(e -> e.getValue().outcome() != Outcome.통과)
                .map(e -> "필수 " + e.getKey() + ": " + e.getValue().outcome().name().replace('_', ' ')).toList();
    }
    static List<String> firstFailures(Path file) throws Exception { return lines(file).stream().map(l -> "처음 실패의 까닭을 모름: " + l).toList(); }
    static List<String> seeded(Path csv) throws Exception {
        if (!Files.exists(csv)) return List.of("증거 없음: 심은 결함의 결과");
        return rows(csv).stream().filter(r -> !r[1].equals("잡음")).map(r -> "심은 결함을 놓침: " + r[0]).toList();
    }
    static List<String> lines(Path file) throws Exception { return !Files.exists(file) ? List.of() : Files.readAllLines(file).stream().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList(); }
    static List<String[]> rows(Path csv) throws Exception { return lines(csv).stream().map(l -> l.split(",")).toList(); }
    static int number(String[] row, int i) { return Integer.parseInt(row[i].strip()); }

    public static void main(String[] args) throws Exception {
        boolean allGo = true;
        for (String folder : args) { var d = decide(Path.of(folder)); allGo &= d.go(); System.out.println(Path.of(folder).getFileName() + ": " + d); }
        System.exit(allGo ? 0 : 1);
    }
}
