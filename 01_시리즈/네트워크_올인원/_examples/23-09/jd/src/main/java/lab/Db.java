package lab;

import java.sql.*;
import java.util.*;
import java.util.concurrent.Callable;
import com.zaxxer.hikari.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** JDBC가 네트워크에서 하는 일을 봐요. MariaDB는 10.0.20.40이에요.
 *  jd Db open     연결을 여는 시간과 조회 한 번의 시간, 그동안 오간 덩어리의 수
 *  jd Db hello    연결 하나를 열어 조회하고 닫기(tcpdump로 볼 때)
 *  jd Db rows     자전거 100대와 저마다의 정류장을 읽는 두 가지 방법
 *  jd Db batch    1,000줄을 넣는 여섯 가지 방법. MySQL(3307)과 그 드라이버도 견줘요
 *  jd Db big      큰 결과를 한꺼번에 읽기와 나눠 읽기
 *  jd Db tx       풀에서 빌려 조회 하나를 하고 돌려줄 때 오가는 수. 거래로 감쌀 때와 아닐 때. 뒤에 mysql을 붙이면 MySQL 드라이버로
 *  jd Db restart  0.1초마다 조회하는 동안 DB가 꺼졌다 켜질 때 */
class Db {
    static final String URL = "jdbc:mariadb://10.0.20.40/shop?user=app&password=pw";
    static double ms(Callable<?> c) throws Exception { long t = System.nanoTime(); c.call(); return (System.nanoTime() - t) / 1e6; }
    static int run(Connection c, String... qs) throws SQLException { try (var s = c.createStatement()) { for (String q : qs) s.execute(q); } return 0; }
    static int one(Connection c, String q) throws SQLException { try (var s = c.createStatement(); var r = s.executeQuery(q)) { int n = 0; while (r.next()) n++; return n; } }

    /** 이 연결로 지금까지 나가고 들어온, 내용이 든 덩어리의 수 */
    static int[] segs(Connection c) throws Exception { int port; try (var s = c.createStatement(); var r = s.executeQuery("SELECT substring_index(host, ':', -1) FROM information_schema.processlist WHERE id = connection_id()")) { r.next(); port = r.getInt(1); }
        var o = new String(new ProcessBuilder("ss", "-tniH", "sport = :" + port).start().getInputStream().readAllBytes()); int[] n = {0, 0};
        for (String w : o.split("\\s+")) { if (w.startsWith("data_segs_out:")) n[0] = Integer.parseInt(w.substring(14)); if (w.startsWith("data_segs_in:")) n[1] = Integer.parseInt(w.substring(13)); } return n; }

    public static void main(String[] a) throws Exception {
        switch (a[0]) { case "open" -> open(); case "hello" -> { try (var c = DriverManager.getConnection(URL)) { one(c, "SELECT 1"); } } case "rows" -> rows(); case "batch" -> batch(); case "big" -> big(); case "tx" -> tx(a.length > 1 ? MY : URL); case "restart" -> restart(a[1]); }
        System.exit(0);
    }

    static void open() throws Exception {
        for (int round = 0; round < 2; round++) for (String tls : new String[]{"disable", "trust"}) { var all = new ArrayList<Double>(); int[] n = null; double q = 0, v = 0;
            for (int i = 0; i < 20; i++) { var box = new Connection[1]; all.add(ms(() -> box[0] = DriverManager.getConnection(URL + "&sslMode=" + tls))); if (i == 0) n = segs(box[0]); one(box[0], "SELECT 1"); q += ms(() -> one(box[0], "SELECT 1")) / 20; v += ms(() -> box[0].isValid(1)) / 20; box[0].close(); }
            Collections.sort(all); if (round == 1) System.out.printf("%-12s 열기 %5.1fms  조회 한 번 %4.1fms  isValid() %4.1fms  여는 동안 보낸 것 %d, 받은 것 %d%n", tls.equals("trust") ? "암호화(TLS)" : "암호화 없음", all.get(10), q, v, n[0] - 1, n[1]); }
    }

    static void rows() throws Exception {
        try (var c = DriverManager.getConnection(URL)) { run(c, "CREATE OR REPLACE TABLE station(id INT PRIMARY KEY, name VARCHAR(40))", "INSERT INTO station SELECT seq, concat('정류장 ', seq) FROM seq_1_to_100", "CREATE OR REPLACE TABLE bike(id INT PRIMARY KEY, station_id INT)", "INSERT INTO bike SELECT seq, seq FROM seq_1_to_100");
            for (int round = 0; round < 3; round++) { boolean show = round == 2;
                double many = ms(() -> { try (var s = c.createStatement(); var r = s.executeQuery("SELECT id, station_id FROM bike")) { while (r.next()) one(c, "SELECT name FROM station WHERE id = " + r.getInt(2)); } return 0; });
                double join = ms(() -> one(c, "SELECT b.id, s.name FROM bike b JOIN station s ON s.id = b.station_id"));
                if (show) System.out.printf("자전거마다 정류장을 물음  조회 101번  %.0fms%n한 번에 이어 물음(JOIN)    조회 1번    %.0fms%n", many, join); } }
    }

    static void batch() throws Exception {
        String[][] ways = {{"MariaDB", "한 줄씩, 줄마다 확정", URL}, {"MariaDB", "한 줄씩, 한 번에 확정", URL}, {"MariaDB", "addBatch(), 기본 설정", URL}, {"MariaDB", "addBatch(), rewrite 켬", URL + "&rewriteBatchedStatements=true"},
            {"MySQL", "addBatch(), 기본 설정", MY}, {"MySQL", "addBatch(), rewrite 켬", MY + "&rewriteBatchedStatements=true"}};
        for (int round = 0; round < 2; round++) for (String[] w : ways) try (var c = DriverManager.getConnection(w[2])) { boolean add = w[1].startsWith("add");
            run(c, "DROP TABLE IF EXISTS ride", "CREATE TABLE ride(id INT AUTO_INCREMENT PRIMARY KEY, bike INT, who VARCHAR(20))"); int q0 = questions(c); int[] n0 = segs(c);
            double t = ms(() -> { if (!w[1].contains("줄마다")) c.setAutoCommit(false);
                try (var p = c.prepareStatement("INSERT INTO ride(bike, who) VALUES (?, ?)")) { for (int i = 0; i < 1000; i++) { p.setInt(1, i); p.setString(2, "mina"); if (add) p.addBatch(); else p.executeUpdate(); } if (add) p.executeBatch(); }
                if (!c.getAutoCommit()) c.commit(); return 0; });
            int[] n1 = segs(c); int q1 = questions(c); if (round == 1) System.out.printf("%-8s %-22s %6.0fms  보낸 덩어리 %,5d  DB가 받은 명령 %,5d%n", w[0], w[1], t, n1[0] - n0[0] - 1, q1 - q0 - 2); }
    }
    static int questions(Connection c) throws SQLException { try (var s = c.createStatement(); var r = s.executeQuery("SHOW SESSION STATUS LIKE 'Questions'")) { r.next(); return r.getInt(2); } }

    static void big() throws Exception {
        try (var c = DriverManager.getConnection(URL)) { run(c, "CREATE OR REPLACE TABLE log(id INT PRIMARY KEY, body VARCHAR(200))", "INSERT INTO log SELECT seq, repeat('x', 200) FROM seq_1_to_300000");
            for (int size : new int[]{0, 1000, 0, 1000}) { System.gc(); long before = used(); long peak = 0, first = 0; long t = System.nanoTime(); int n = 0;
                try (var s = c.createStatement()) { s.setFetchSize(size); try (var r = s.executeQuery("SELECT id, body FROM log")) { while (r.next()) { if (n++ == 0) { first = System.nanoTime() - t; System.gc(); peak = used() - before; } } } }
                System.out.printf("setFetchSize(%4d)  첫 줄까지 %4.0fms  다 읽기까지 %4.0fms  첫 줄에서 쥔 메모리 %3dMB%n", size, first / 1e6, (System.nanoTime() - t) / 1e6, peak >> 20); } }
    }
    static long used() { var r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory(); }

    static HikariDataSource pool(int size, String... more) { var h = new HikariConfig(); h.setJdbcUrl(URL); h.setMaximumPoolSize(size); h.setConnectionTimeout(3000); for (String m : more) h.addDataSourceProperty(m.split("=")[0], m.split("=")[1]); return new HikariDataSource(h); }

    /** 스프링의 @Transactional과 같은 부품(TransactionTemplate)으로 조회 하나를 감싸요 */
    static final String MY = "jdbc:mysql://10.0.20.40:3307/shop?user=root&password=pw&sslMode=DISABLED&allowPublicKeyRetrieval=true";
    static void tx(String url) throws Exception {
        try (var c = DriverManager.getConnection(url)) { run(c, "DROP TABLE IF EXISTS bike", "CREATE TABLE bike(id INT PRIMARY KEY, station_id INT)", "INSERT INTO bike VALUES (7, 7)"); }
        for (String how : new String[]{"거래 없이", "거래 없이, 빌릴 때마다 살아 있는지 확인", "거래", "거래, 풀의 자동 확정을 끔", "읽기 전용 거래", "읽기 전용 거래, 풀의 자동 확정을 끔"}) {
            System.setProperty("com.zaxxer.hikari.aliveBypassWindowMs", how.contains("확인") ? "-1" : "500");
            var h = new HikariConfig(); h.setJdbcUrl(url); h.setMaximumPoolSize(1); h.setAutoCommit(!how.contains("끔"));
            try (var pool = new HikariDataSource(h)) { double all = 0; var db = new JdbcTemplate(pool); var tx = new TransactionTemplate(new JdbcTransactionManager(pool)); tx.setReadOnly(how.startsWith("읽기"));
                Callable<Integer> ask = () -> db.queryForObject("SELECT station_id FROM bike WHERE id = 7", Integer.class);
                for (int i = 0; i < 60; i++) { double t = ms(() -> how.startsWith("거래 없이") ? ask.call() : tx.execute(x -> { try { return ask.call(); } catch (Exception e) { throw new IllegalStateException(e); } })); if (i >= 10) all += t / 50; }
                System.out.printf("%6.1fms  왕복 %.0f번  %s%n", all, all / rtt(), how); } }
    }
    static double rtt = 0;
    static double rtt() throws Exception { if (rtt == 0) try (var c = DriverManager.getConnection(URL)) { for (int i = 0; i < 40; i++) { double t = ms(() -> one(c, "SELECT 1")); if (i >= 20) rtt += t / 20; } } return rtt; }

    static void restart(String how) throws Exception {
        try (var pool = pool(5)) { long start = System.nanoTime(); boolean ok = true; int n = 0, bad = 0;
            while (n++ < Integer.parseInt(how) * 10) { double now = (System.nanoTime() - start) / 1e9; String e = null; double t = 0;
                try { t = ms(() -> { try (var c = pool.getConnection()) { return one(c, "SELECT 1"); } }); } catch (SQLException x) { bad++; e = x.getClass().getSimpleName() + ": " + x.getMessage().replaceAll("\\s+", " "); }
                if ((e == null) != ok || e != null && bad < 4) System.out.printf("%5.1f초  %s%n", now, e == null ? "다시 됨" : e.substring(0, Math.min(150, e.length()))); ok = e == null; Thread.sleep(100); }
            System.out.println("실패한 조회 " + bad + "번"); }
    }
}
