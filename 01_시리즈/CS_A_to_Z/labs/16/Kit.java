import java.io.*;
import java.net.Socket;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** 이 폴더의 실습이 함께 쓰는 도구예요. DB 연결 묶음, 아주 작은 Redis 클라이언트, 지도 데이터 만들기 */
final class Kit {
    static final int AREAS = 40, BIKES = 1_500;                      // 구역 40개, 구역마다 자전거 1,500대
    static final String URL = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab?user=postgres&password=lab");

    /** 정한 수만큼만 연결을 빌려주는 묶음 */
    static final class Pool<T> {
        final BlockingQueue<T> free = new LinkedBlockingQueue<>();
        Pool(int size, Callable<T> make) throws Exception { for (int i = 0; i < size; i++) free.add(make.call()); }
        <R> R use(Work<T, R> work) throws Exception { T one = free.take(); try { return work.run(one); } finally { free.add(one); } }
        /** 정한 시간 안에 빌리지 못하면 포기해요 */
        <R> R use(long waitMs, Work<T, R> work) throws Exception {
            T one = free.poll(waitMs, TimeUnit.MILLISECONDS); if (one == null) throw new TimeoutException("풀에서 기다리다 포기");
            try { return work.run(one); } finally { free.add(one); }
        }
    }
    interface Work<T, R> { R run(T t) throws Exception; }

    static Connection db() throws SQLException { return DriverManager.getConnection(URL); }

    static void prepare() throws SQLException {
        try (Connection c = db(); Statement s = c.createStatement()) {
            s.execute("drop table if exists map_bike; drop table if exists map_area");
            s.execute("create table map_bike (area int, bike_id text, status text not null, primary key (area, bike_id))");
            s.execute("create table map_area (area int primary key, version bigint not null)");
            s.execute("insert into map_area select a, 1 from generate_series(0, " + (AREAS - 1) + ") a");
            s.execute("insert into map_bike select a, 'B' || b, 'AVAILABLE' from generate_series(0, " + (AREAS - 1) + ") a, generate_series(1, " + BIKES + ") b");
            s.execute("vacuum analyze map_bike");
        }
    }

    // region query
    /** 원본에서 읽은 지도 한 칸: "빌릴 수 있는 대수:버전" */
    static String readArea(Connection c, int area) throws SQLException {
        try (PreparedStatement q = c.prepareStatement("""
                select (select count(*) from map_bike where area = ? and status = 'AVAILABLE') || ':' ||
                       (select version from map_area where area = ?)""")) {
            q.setInt(1, area); q.setInt(2, area);
            try (ResultSet r = q.executeQuery()) { r.next(); return r.getString(1); }
        }
    }
    // endregion
    static long version(String cell) { return Long.parseLong(cell.substring(cell.indexOf(':') + 1)); }

    /** 인기 순위가 r인 구역은 1/r에 비례해서 뽑혀요 */
    static int[] skewed(int n, long seed) {
        double[] sum = new double[AREAS]; double t = 0;
        for (int i = 0; i < AREAS; i++) sum[i] = t += 1.0 / (i + 1);
        Random rnd = new Random(seed); int[] out = new int[n];
        for (int k = 0; k < n; k++) { double x = rnd.nextDouble() * t; int i = 0; while (sum[i] < x) i++; out[k] = i; }
        return out;
    }

    /** 명령 몇 개만 보낼 줄 아는 Redis 클라이언트 */
    static final class Redis implements AutoCloseable {
        final Socket socket; final InputStream in; final OutputStream out;
        Redis() throws IOException { socket = new Socket("localhost", 6379); socket.setTcpNoDelay(true); in = new BufferedInputStream(socket.getInputStream()); out = socket.getOutputStream(); }
        Object call(String... words) throws IOException { send(words); return read(); }
        void send(String... words) throws IOException {
            StringBuilder b = new StringBuilder("*" + words.length + "\r\n");
            for (String w : words) b.append('$').append(w.getBytes("UTF-8").length).append("\r\n").append(w).append("\r\n");
            out.write(b.toString().getBytes("UTF-8")); out.flush();
        }
        Object read() throws IOException {
            String line = line(); char kind = line.charAt(0); String rest = line.substring(1);
            return switch (kind) {
                case '+' -> rest;
                case ':' -> Long.parseLong(rest);
                case '$' -> { int n = Integer.parseInt(rest); if (n < 0) yield null; byte[] b = in.readNBytes(n); in.readNBytes(2); yield new String(b, "UTF-8"); }
                case '*' -> { List<Object> l = new ArrayList<>(); for (int i = Integer.parseInt(rest); i > 0; i--) l.add(read()); yield l; }
                default -> throw new IOException(line);
            };
        }
        private String line() throws IOException {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            for (int c; (c = in.read()) != '\r'; ) { if (c < 0) throw new EOFException("연결이 끊겼어요"); b.write(c); }
            in.read(); return b.toString("UTF-8");
        }
        public void close() throws IOException { socket.close(); }
    }
}
