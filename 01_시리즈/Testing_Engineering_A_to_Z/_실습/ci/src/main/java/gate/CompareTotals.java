package gate;

import java.sql.DriverManager;
import java.util.*;

/** 같은 지급 자료를 합계로 한 번, 대여마다 한 번 견줘요. 메모리 안의 H2를 써요. */
public class CompareTotals {
    public static void main(String[] args) throws Exception {
        var cases = new LinkedHashMap<String, String>();
        cases.put("R1만 두 번", "(1,'A','R1','RETURN',200), (2,'A','R1','RETURN',200)");
        cases.put("맞는 자료", "(1,'A','R1','RETURN',200), (2,'A','R2','RETURN',200)");
        cases.put("지역 B의 R1이 더 있음", "(1,'A','R1','RETURN',200), (2,'A','R2','RETURN',200), (3,'B','R1','RETURN',200)");
        cases.put("R2가 199점", "(1,'A','R1','RETURN',200), (2,'A','R2','RETURN',199)");
        cases.put("R1에 100점씩 두 번", "(1,'A','R1','RETURN',100), (2,'A','R1','RETURN',100), (3,'A','R2','RETURN',200)");
        try (var db = DriverManager.getConnection("jdbc:h2:mem:")) {
            Reconcile.createTables(db);
            db.createStatement().execute("INSERT INTO reward_due VALUES ('A','R1','RETURN',200), ('A','R2','RETURN',200)");
            for (var c : cases.entrySet()) {
                db.createStatement().execute("DELETE FROM grant_import"); db.createStatement().execute("INSERT INTO grant_import VALUES " + c.getValue());
                System.out.println("[" + c.getKey() + "]");
                System.out.println("  합계: 예정 " + Reconcile.totals(db, "expected_points", "reward_due") + ", 실제 " + Reconcile.totals(db, "points", "grant_import") + (Reconcile.sameTotals(db) ? ". 같음" : ". 다름"));
                var found = Reconcile.find(db);
                System.out.println("  대여마다:" + (found.isEmpty() ? " 이상 없음" : ""));
                found.forEach(f -> System.out.println("    " + f));
            }
        }
    }
}
