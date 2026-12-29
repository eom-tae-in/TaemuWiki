package ch18;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;

/** 대여 목록을 한 쪽씩 넘기는 동안 새 대여가 생기고 지워져요. 빠지거나 두 번 나오는 것을 세요. */
public class PageShift {
    interface Next { List<String> page(Connection c, int no, String last) throws Exception; }
    // #region three
    static List<String> skip(Connection c, int no, String last) throws Exception {
        return rows(c, """
            SELECT id, at FROM feed
             ORDER BY at DESC, id DESC LIMIT 10 OFFSET ?""", no * 10);
    }
    static List<String> afterTime(Connection c, int no, String last) throws Exception {
        return rows(c, """
            SELECT id, at FROM feed WHERE at < ?::int
             ORDER BY at DESC, id DESC LIMIT 10""", last.split(" \\| ")[1]);
    }
    static List<String> afterRow(Connection c, int no, String last) throws Exception {
        var cell = last.split(" \\| ");                          // 마지막 줄의 번호와 시각
        return rows(c, """
            SELECT id, at FROM feed WHERE (at, id) < (?::int, ?::int)
             ORDER BY at DESC, id DESC LIMIT 10""", cell[1], cell[0]);
    }
    // #endregion
    static void run(String title, Next next) throws Exception {
        try (var c = open()) {
            // 100건. 같은 시각(at)에 네 건씩 있어요
            script(c, "DROP TABLE IF EXISTS feed; CREATE TABLE feed(id int PRIMARY KEY, at int); INSERT INTO feed SELECT g, g / 4 FROM generate_series(1, 100) g");
            var seen = new ArrayList<Integer>(); String last = "1000000 | 1000000"; var gone = new HashSet<Integer>();
            for (int no = 0; no < 12; no++) {
                var page = next.page(c, no, last); if (page.isEmpty()) break;
                for (var r : page) seen.add(Integer.parseInt(r.split(" \\| ")[0])); last = page.getLast();
                if (no == 1) write(c, "INSERT INTO feed VALUES (201, 90), (202, 91), (203, 92)");              // 둘째 쪽을 읽은 뒤 새 대여 셋
                if (no == 4) for (int id : new int[]{99, 98, 97, 96, 95}) { write(c, "DELETE FROM feed WHERE id = ?", id); gone.add(id); }   // 다섯째 쪽을 읽은 뒤 앞의 다섯 건 삭제
            }
            var twice = seen.size() - new HashSet<>(seen).size(); int missed = 0;
            for (int id = 1; id <= 100; id++) if (!seen.contains(id) && !gone.contains(id)) missed++;
            say("%-24s 두 번 나온 것 %d건, 빠진 것 %d건", title, twice, missed);
        }
    }
    public static void main(String[] a) throws Exception {
        run("앞을 건너뛰기(OFFSET)", PageShift::skip); run("시각만으로 이어 읽기", PageShift::afterTime); run("시각과 번호로 이어 읽기", PageShift::afterRow);
    }
}
