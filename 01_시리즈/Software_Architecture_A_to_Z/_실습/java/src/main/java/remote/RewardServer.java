package remote;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.sql.Connection;
import java.time.Instant;
import java.util.concurrent.Executors;
import tools.jackson.databind.json.JsonMapper;

/** 따로 떼어 낸 보상 서비스. 대여의 클래스를 하나도 쓰지 않아요. 표는 benefits 스키마에 있어요. */
public class RewardServer {
    static final JsonMapper JSON = JsonMapper.builder().configure(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false).build();
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    //#region own
    /** 보상이 스스로 정한 모양. 필요한 칸만 읽어요. */
    record Incoming(String tenant, String eventId, String rentalId,
                    String rider, Instant returnedAt) { }
    //#endregion

    //#region post
    static String post(Connection db, Incoming e) throws Exception {
        db.setAutoCommit(false);
        try {
            if (write(db, "INSERT INTO benefits.inbox VALUES(?, ?)"
                    + " ON CONFLICT DO NOTHING", e.tenant(), e.eventId()) == 0)
                return "SEEN_EVENT";
            int points = e.returnedAt().isBefore(CUT) ? 200 : 300;
            int added = write(db, "INSERT INTO benefits.ledger VALUES(?, ?, ?, ?)"
                    + " ON CONFLICT DO NOTHING",
                    e.tenant(), e.rentalId(), e.rider(), points);
            db.commit();
            return added == 1 ? "POSTED" : "ALREADY_PAID";
        } finally { db.rollback(); }
    }
    //#endregion

    public static void tables(Connection db) { sql(db, "DROP SCHEMA IF EXISTS benefits CASCADE", "CREATE SCHEMA benefits", "CREATE TABLE benefits.inbox(tenant text, event_id text, PRIMARY KEY(tenant, event_id))", "CREATE TABLE benefits.ledger(tenant text, rental_id text, rider text, points int, PRIMARY KEY(tenant, rental_id))"); }
    static void answer(HttpExchange x, int code, String body) throws java.io.IOException { byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close(); }

    /** args: 답을 끊을 횟수, 답하기 전에 쉬는 ms */
    public static void main(String[] args) throws Exception {
        var lose = new java.util.concurrent.atomic.AtomicInteger(args.length > 0 ? Integer.parseInt(args[0]) : 0); int wait = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newFixedThreadPool(8));
        var pool = new com.zaxxer.hikari.HikariDataSource(); pool.setJdbcUrl(System.getenv("PG_URL")); pool.setMaximumPoolSize(4);
        s.createContext("/credits", x -> {
            String body = new String(x.getRequestBody().readAllBytes(), "UTF-8");
            try (var db = pool.getConnection()) {
                nap(wait); String result = post(db, JSON.readValue(body, Incoming.class));
                if (lose.getAndDecrement() > 0) { x.close(); return; }          // 저장은 했는데 답이 사라져요
                answer(x, 200, "{\"result\":\"" + result + "\"}");
            } catch (Exception e) { answer(x, 500, "{\"error\":\"" + reason(e) + "\"}"); }
        });
        s.createContext("/ask", x -> { nap(wait); answer(x, 200, "ok"); });
        s.start(); System.out.println("PORT " + s.getAddress().getPort()); System.out.flush();
    }
}
