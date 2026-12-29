package ch22;

import static lab.Lab.*;

import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** 원본에 쓰는 앱. 답을 받은 것만 세요. 인자: 할 일, 원본 주소 */
public class Cut {
    public static void main(String[] a) throws Exception {
        try (var c = DriverManager.getConnection(a[1])) {
            switch (a[0]) {
                case "time" -> {                                            // 저장 한 번에 얼마나 걸리나
                    var took = new ArrayList<Double>();
                    for (int i = 0; i < 100; i++) { long t = System.nanoTime(); write(c, "INSERT INTO paid(note) VALUES ('재기')"); took.add((System.nanoTime() - t) / 1e6); }
                    say("  저장 한 번의 중앙값 %.1fms", percentile(took, 50));
                }
                case "one" -> {                                             // 2초 안에 답이 오나
                    // #region one
                    try (var s = c.createStatement()) {
                        s.setQueryTimeout(2);
                        s.executeUpdate("INSERT INTO paid(note) VALUES ('끊긴 동안')");
                        var hint = s.getWarnings();
                        say("  저장: 됐다고 답함%s", hint == null ? "" : " + 경고: " + hint.getMessage());
                    } catch (SQLException e) {
                        say("  저장: 오류 %s", e.getSQLState());
                    }
                    // #endregion
                }
                case "burst" -> {                                           // 원본이 꺼질 때까지 쓰면서, 답을 받은 번호를 적어 둬요
                    int n = 0;
                    try { while (true) { write(c, "INSERT INTO paid(note) VALUES ('승인')"); n++; Files.writeString(Path.of(a[2]), "" + n); } } catch (SQLException e) { say("  원본이 꺼지기 전에 '됐다'고 답한 것 %d건", n); }
                }
                default -> throw new IllegalArgumentException(a[0]);
            }
        }
    }
}
