package ch48;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;

/** 지역마다 DB를 하나씩 둬요. 한 곳이 멈춰도 나머지는 되지만, 고치는 일과 모아 보는 일은 지역 수만큼이에요. */
public class Cells {
    static final List<String> REGIONS = List.of("a", "b", "c", "d");
    static Connection at(String region) throws SQLException { return DriverManager.getConnection(pgUrl().replace("/postgres?", "/region_" + region + "?") + "&connectTimeout=1"); }
    static String each(String sql) {
        var out = new ArrayList<String>(); for (var r : REGIONS) try (var c = at(r)) { out.add(r.toUpperCase() + " " + one(c, sql)); } catch (SQLException e) { out.add(r.toUpperCase() + " 답 없음"); }
        return String.join(", ", out);
    }
    // #region migrate
    static String migrate(int to, String sql) {
        var out = new ArrayList<String>();
        for (var region : REGIONS)
            try (var c = at(region)) {
                c.setAutoCommit(false);                 // 지역마다 거래가 따로예요. 네 곳을 한 번에 되돌릴 수는 없어요
                script(c, sql);
                write(c, "UPDATE schema_version SET v = ?", to);
                c.commit(); out.add(region.toUpperCase() + " 성공");
            } catch (SQLException e) {
                out.add(region.toUpperCase() + " 실패"); break;            // 멈춰요. 뒤의 지역은 손대지 않아요
            }
        return String.join(", ", out);
    }
    // #endregion
    public static void main(String[] a) throws Exception {
        try (var c = open()) { for (var r : REGIONS) { script(c, "DROP DATABASE IF EXISTS region_" + r + " WITH (FORCE)"); script(c, "CREATE DATABASE region_" + r); } }
        for (var r : REGIONS) try (var c = at(r)) { script(c, "CREATE TABLE schema_version(v int); INSERT INTO schema_version VALUES (1); CREATE TABLE rides(id bigint PRIMARY KEY, fee int); INSERT INTO rides SELECT g, 1000 FROM generate_series(1, 100) g"); }
        try (var c = at("c")) { script(c, "UPDATE rides SET fee = -500 WHERE id = 7"); }         // C에만 있는 옛 손보정
        say("[요금은 0 이상이라는 규칙을 네 지역에 더함]"); say("  %s", migrate(2, "ALTER TABLE rides ADD CONSTRAINT fee_ok CHECK (fee >= 0)"));
        say("  지금 판: %s", each("SELECT v FROM schema_version"));
        say("[B지역의 DB가 멈춤]"); try (var c = open()) { script(c, "ALTER DATABASE region_b ALLOW_CONNECTIONS false"); }
        say("  대여 저장: %s", each("INSERT INTO rides VALUES (101, 1000) RETURNING '됨'"));
        say("  전국 합계: %s", each("SELECT count(*)::text || '건' FROM rides"));
        try (var c = open()) { for (var r : REGIONS) script(c, "DROP DATABASE IF EXISTS region_" + r + " WITH (FORCE)"); }
    }
}
