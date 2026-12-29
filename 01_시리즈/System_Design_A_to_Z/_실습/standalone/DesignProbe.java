import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public class DesignProbe {
    record Result(int code, String value) {}
    static String dbUrl;
    static URI endpoint;
    static final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();
    static final CyclicBarrier pair = new CyclicBarrier(2);
    static final CountDownLatch committed = new CountDownLatch(1);

    static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected result");
    }
    static Connection open() throws SQLException {
        return DriverManager.getConnection(dbUrl, "lab07", System.getenv("LAB07_PASSWORD"));
    }
    static PreparedStatement sql(Connection c, String q, Object... args) throws SQLException {
        var s = c.prepareStatement(q);
        for (int i=0; i<args.length; i++) s.setObject(i+1, args[i]);
        return s;
    }
    static int write(Connection c, String q, Object... args) throws SQLException {
        try (var s = sql(c, q, args)) { return s.executeUpdate(); }
    }
    static int count(Connection c, String q) throws SQLException {
        try (var s = c.createStatement(); var rs = s.executeQuery(q)) {
            rs.next();
            return rs.getInt(1);
        }
    }
    static void init() throws SQLException {
        try (var c = open()) {
            write(c, """
                CREATE TABLE intents(
                  t text, u text, k text, bike text NOT NULL,
                  id bigint GENERATED ALWAYS AS IDENTITY,
                  decision text NOT NULL DEFAULT 'NEW',
                  PRIMARY KEY(t,u,k), UNIQUE(t,id))
                """);
            write(c, """
                CREATE TABLE bikes(
                  t text, bike text, v bigint NOT NULL DEFAULT 7, held bigint,
                  PRIMARY KEY(t,bike), UNIQUE(t,held),
                  FOREIGN KEY(t,held) REFERENCES intents(t,id))
                """);
            write(c, """
                CREATE TABLE outbox(
                  t text, id bigint, action text, PRIMARY KEY(t,id,action),
                  FOREIGN KEY(t,id) REFERENCES intents(t,id))
                """);
            write(c, "INSERT INTO bikes(t,bike) VALUES " +
                    "('A','B17'),('A','B18'),('A','B19'),('A','B20'),('B','B17')");
        }
    }
    static Result claim(String t, String u, String k, String bike, String test)
            throws Exception {
        try (var c = open()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                write(c, "SET LOCAL lock_timeout='5s'");
                if (test.equals("pair")) pair.await(8, TimeUnit.SECONDS);
                int created = write(c, """
                    INSERT INTO intents(t,u,k,bike) VALUES(?,?,?,?)
                    ON CONFLICT(t,u,k) DO NOTHING
                    """, t,u,k,bike);
                long id;
                String original, decision;
                try (var s = sql(c, """
                        SELECT id,bike,decision FROM intents WHERE t=? AND u=? AND k=?
                        """, t,u,k); var rs = s.executeQuery()) {
                    check(rs.next());
                    id = rs.getLong(1);
                    original = rs.getString(2);
                    decision = rs.getString(3);
                }
                if (!original.equals(bike)) {
                    c.rollback();
                    return new Result(422, "KEY_REUSED");
                }
                if (created == 1) {
                    int n = write(c, """
                        UPDATE bikes SET held=?, v=v+1
                        WHERE t=? AND bike=? AND held IS NULL
                        """, id,t,bike);
                    if (test.equals("fail")) {
                        check(n == 1);
                        c.rollback();
                        return new Result(503, "ROLLED_BACK");
                    }
                    decision = n == 1 ? "HELD" : "TAKEN";
                    if (n == 1) write(c,
                        "INSERT INTO outbox VALUES(?,?,'UNLOCK')", t,id);
                    write(c, "UPDATE intents SET decision=? WHERE t=? AND id=?",
                            decision,t,id);
                }
                check(Set.of("HELD","TAKEN").contains(decision));
                c.commit();
                return decision.equals("HELD")
                    ? new Result(202, "HELD R" + id) : new Result(409, "TAKEN");
            } catch (Exception | AssertionError ex) {
                c.rollback();
                throw ex;
            }
        }
    }
    static void handle(HttpExchange x) throws java.io.IOException {
        try (x) {
            if (!x.getRequestMethod().equals("POST")) {
                x.sendResponseHeaders(405, -1);
                return;
            }
            var fields = new String(x.getRequestBody().readNBytes(80),
                    StandardCharsets.UTF_8).split(" ", -1);
            if (fields.length != 5) {
                x.sendResponseHeaders(400, -1);
                return;
            }
            Result r;
            try {
                r = claim(fields[0], fields[1], fields[2], fields[3], fields[4]);
            } catch (Exception | AssertionError ex) {
                ex.printStackTrace();
                x.sendResponseHeaders(500, -1);
                return;
            }
            if (fields[4].equals("drop") && r.code == 202) {
                committed.countDown();
                return;
            }
            var bytes = r.value.getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(r.code, bytes.length);
            x.getResponseBody().write(bytes);
        }
    }
    static Result post(String body) throws Exception {
        var req = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(18))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var res = client.send(req, HttpResponse.BodyHandlers.ofString());
        return new Result(res.statusCode(), res.body());
    }
    static List<Result> race(String l, String r) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> post(l + " pair"));
            var b = pool.submit(() -> post(r + " pair"));
            return List.of(a.get(22, TimeUnit.SECONDS), b.get(22, TimeUnit.SECONDS));
        }
    }
    static void initial() throws Exception {
        init();
        try {
            post("A U1 K1 B17 drop");
            throw new AssertionError("expected missing response");
        } catch (java.io.IOException expected) {
            check(committed.await(5,TimeUnit.SECONDS));
        }
        var replay = post("A U1 K1 B17 normal");
        var changed = post("A U1 K1 B18 normal");
        var other = post("A U2 K1 B17 normal");
        var tenant = post("B U1 K1 B17 normal");
        check(replay.equals(new Result(202, "HELD R1")) && changed.code == 422
                && other.code == 409 && tenant.code == 202);
        System.out.println("lost -> " + replay.value + ", mismatch=422, other=409, B=202");
        var diff = race("A U2 K2 B18","A U3 K2 B18");
        var codes = diff.stream().map(Result::code).sorted().toList();
        var same = race("A U4 K3 B19","A U4 K3 B19");
        check(codes.equals(List.of(202,409)));
        check(same.get(0).equals(same.get(1)) && same.get(0).code == 202);
        check(post("A U5 K4 B20 fail").code == 503);
        System.out.println("different=" + codes + ", same=one ID, rollback=503");
    }
    static void verify(String stage, int n) throws SQLException {
        try (var c = open()) {
            check(count(c, "SELECT count(*) FROM intents WHERE decision='HELD'") == n);
            check(count(c, "SELECT count(*) FROM intents WHERE decision='TAKEN'") == 2);
            check(count(c, "SELECT count(*) FROM intents") == n + 2);
            check(count(c, "SELECT count(*) FROM bikes WHERE held IS NOT NULL") == n);
            check(count(c, "SELECT count(*) FROM outbox") == n);
            check(count(c, """
                 SELECT count(*) FROM bikes b JOIN intents i ON (b.t=i.t AND b.held=i.id)
                 JOIN outbox o ON (o.t=i.t AND o.id=i.id)
                 WHERE b.bike=i.bike AND i.decision='HELD' AND o.action='UNLOCK' AND b.v=8
                 """) == n);
            int b20 = count(c, "SELECT count(*) FROM bikes WHERE t='A' AND bike='B20' AND held IS NOT NULL");
            check(b20 == n-4);
            System.out.println(stage + " held=" + n + " outbox=" + n + " B20=" + b20);
        }
    }
    public static void main(String[] args) throws Exception {
        String stage = args[0];
        int port = Integer.parseInt(args[1]);
        dbUrl = "jdbc:postgresql://127.0.0.1:" + port +
                "/postgres?connectTimeout=5&socketTimeout=15";
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),16);
        var executor = Executors.newFixedThreadPool(4);
        server.setExecutor(executor);
        server.createContext("/holds", DesignProbe::handle);
        server.start();
        endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/holds");
        try {
            switch(stage) {
                case "initial" -> initial();
                case "later" -> check(post("A U5 K4 B20 normal").code == 202);
                case "restored" -> check(post("A U1 K1 B17 normal").value.equals("HELD R1"));
                default -> throw new IllegalArgumentException();
            }
            verify(stage, stage.equals("later") ? 5 : 4);
        } finally {
            server.stop(0);
            executor.shutdownNow();
            client.close();
        }
    }
}
