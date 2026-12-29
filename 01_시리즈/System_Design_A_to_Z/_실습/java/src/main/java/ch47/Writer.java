package ch47;

import static lab.Lab.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** 0.02초마다 대여 하나를 저장해요. 어디에 쓸지는 파일 한 줄로 받고, 답을 받은 번호만 적어 둬요.
 *  쓰는 법: Writer 주소파일 답받은번호파일 멈춤파일 */
public class Writer {
    public static void main(String[] a) throws Exception {
        Path where = Path.of(a[0]), stop = Path.of(a[2]); var acked = new ArrayList<Integer>(); var gaps = new ArrayList<String>();
        Connection c = null; String now = ""; long last = System.nanoTime(), begin = last;
        for (int n = 1; !Files.exists(stop); ) {
            String to = Files.readString(where).strip();
            try {
                if (!to.equals(now) || c == null || c.isClosed()) {
                    if (c != null) try { c.close(); } catch (SQLException ignored) { }
                    c = null; if (to.equals("멈춤")) { Thread.sleep(5); continue; }
                    DriverManager.setLoginTimeout(1); c = DriverManager.getConnection(to + "&connectTimeout=1&socketTimeout=1"); now = to;
                }
                // 답을 못 받은 번호는 같은 번호로 다시 보내요. 이미 있으면 그대로 두고요
                write(c, "INSERT INTO rides(id, region) VALUES (?, current_setting('app.region')) ON CONFLICT DO NOTHING", n);
                acked.add(n++); long t = System.nanoTime();
                if (acked.size() == 1) begin = t; else if (t - last > 250e6) gaps.add("시작하고 %.1f초부터 %.1f초 동안 저장이 멈춤".formatted((last - begin) / 1e9, (t - last) / 1e9));
                last = t; Thread.sleep(20);
            } catch (SQLException e) { if (c != null) try { c.close(); } catch (SQLException ignored) { } c = null; now = ""; Thread.sleep(50); }
        }
        Files.write(Path.of(a[1]), acked.stream().map(String::valueOf).toList());
        gaps.forEach(g -> say("  %s", g));
        System.exit(0);
    }
}
