package gate;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

/** 주기로 한 보상과 실제로 준 보상을 대여마다 견줘요. */
public class Reconcile {
    public record Finding(String tenant, String ride, Integer expected, int count, int points) {
        // #region kind
        public String kind() {
            if (expected == null) return "예정 없음";
            if (count == 0) return "누락";
            if (count > 1) return "중복";
            return "금액 다름";
        }
        // #endregion
        @Override public String toString() {
            return "%s/%s 예정 %s, 실제 %d건 %d점: %s".formatted(tenant, ride, expected == null ? "없음" : expected + "점", count, points, kind());
        }
    }

    // #region totals
    /** 허술한 확인. 전체 건수와 전체 점수만 봐요. */
    public static boolean sameTotals(Connection db) throws SQLException {
        return totals(db, "expected_points", "reward_due")
                .equals(totals(db, "points", "grant_import"));
    }
    public static String totals(Connection db, String column, String table)
            throws SQLException {
        try (var r = db.createStatement().executeQuery(
                "SELECT COUNT(*), COALESCE(SUM(" + column + "), 0) FROM " + table)) {
            r.next();
            return r.getInt(1) + "건 " + r.getInt(2) + "점";
        }
    }
    // #endregion

    // #region find
    /** 대여마다 견줘서 이상한 것만 돌려줘요. 모두 맞으면 빈 목록이에요. */
    public static List<Finding> find(Connection db) throws SQLException {
        var found = new ArrayList<Finding>();
        try (var r = db.createStatement().executeQuery(sql("reconcile.sql"))) {
            while (r.next()) found.add(new Finding(r.getString("tenant_id"), r.getString("ride_id"),
                    (Integer) r.getObject("expected_points"),
                    r.getInt("grant_count"), r.getInt("granted_points")));
        }
        return found;
    }
    // #endregion

    public static void createTables(Connection db) throws SQLException {
        for (String one : sql("reward_check.sql").split(";")) if (!one.isBlank()) db.createStatement().execute(one);
    }
    static String sql(String name) {
        try (var in = Reconcile.class.getResourceAsStream("/" + name)) { return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip().replaceAll(";$", ""); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
