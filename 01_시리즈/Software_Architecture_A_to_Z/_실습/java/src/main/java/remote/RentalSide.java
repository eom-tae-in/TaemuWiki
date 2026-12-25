package remote;

import static kit.Kit.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.sql.Connection;
import java.time.Duration;
import java.time.Instant;

/** 대여 쪽. 반납과 보낼 일을 한 커밋에 적고, 따로 켜진 보상에 HTTP로 날라요. */
public class RentalSide {
    public static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofMillis(500)).build();
    public static void tables(Connection db) { sql(db, "DROP SCHEMA IF EXISTS rides CASCADE", "CREATE SCHEMA rides", "CREATE TABLE rides.rental(tenant text, id text, rider text, returned_at timestamptz, PRIMARY KEY(tenant, id))", "CREATE TABLE rides.outbox(id bigserial PRIMARY KEY, tenant text, event_id text, body text, created_at timestamptz DEFAULT clock_timestamp(), delivered boolean DEFAULT false)"); }

    //#region close
    /** 반납. 보상이 살아 있는지 묻지 않아요. */
    public static void close(Connection db, String tenant, String rental,
            String event, String rider, Instant at) throws Exception {
        db.setAutoCommit(false);
        write(db, "INSERT INTO rides.rental VALUES(?, ?, ?, ?::timestamptz)",
                tenant, rental, rider, at.toString());
        write(db, "INSERT INTO rides.outbox(tenant, event_id, body)"
                + " VALUES(?, ?, ?)",
                tenant, event, json(tenant, rental, event, rider, at));
        db.commit();
    }
    //#endregion
    static String json(String tenant, String rental, String event, String rider, Instant at) { return """
            {"type":"rental.returned","schemaVersion":1,"source":"rental","tenant":"%s","eventId":"%s","rentalId":"%s","rider":"%s","bike":"B17","returnedAt":"%s"}""".formatted(tenant, event, rental, rider, at); }

    //#region relay
    /** 미확인 하나를 보내요. 답을 받아야 확인으로 바꿔요. */
    public static String deliverOne(Connection db, int port) throws Exception {
        var next = rows(db, "SELECT id, body FROM rides.outbox"
                + " WHERE NOT delivered ORDER BY id LIMIT 1");
        db.commit();                                 // 보내는 동안 DB를 안 쥐어요
        if (next.isEmpty()) return null;
        String[] m = next.getFirst().split(" \\| ", 2);
        var request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/credits"))
                .timeout(Duration.ofSeconds(1))
                .POST(HttpRequest.BodyPublishers.ofString(m[1])).build();
        var answer = HTTP.send(request, BodyHandlers.ofString());
        if (answer.statusCode() != 200) return "거절 " + answer.statusCode();
        write(db, "UPDATE rides.outbox SET delivered = true WHERE id = " + m[0]);
        db.commit(); return answer.body();
    }
    //#endregion
    public static int waiting(Connection db) throws Exception { int n = Integer.parseInt(one(db, "SELECT count(*) FROM rides.outbox WHERE NOT delivered")); if (!db.getAutoCommit()) db.commit(); return n; }
}
