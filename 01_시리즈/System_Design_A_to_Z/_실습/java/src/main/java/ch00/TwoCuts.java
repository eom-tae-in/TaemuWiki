package ch00;

import static lab.Lab.*;

import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.*;

/** 응답이 끊긴 자리가 커밋 앞일 때와 뒤일 때, 앱의 화면은 같고 DB는 달라요. */
public class TwoCuts {
    static URI rent;
    static final HttpClient app = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    // #region handle
    static void handle(HttpExchange x) throws IOException {
        byte[] sent = x.getRequestBody().readAllBytes();
        String[] in = new String(sent, StandardCharsets.UTF_8).split(" ");
        String user = in[0], key = in[1], bike = in[2], cut = in[3];
        try (x; var c = open()) {
            c.setAutoCommit(false);
            String answer = decide(c, user, key, bike);      // 같은 키면 지난 결정을 찾아요
            if (cut.equals("커밋전")) { c.rollback(); return; }  // 저장하지 못하고 끊김
            c.commit();
            if (cut.equals("커밋후")) return;                    // 저장했는데 답을 못 보냄
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(answer.startsWith("R") ? 202 : 409, body.length);
            x.getResponseBody().write(body);
        } catch (java.sql.SQLException e) { throw new IOException(e); }
    }
    // #endregion

    // #region decide
    static String decide(java.sql.Connection c, String user, String key, String bike) throws java.sql.SQLException {
        int first = write(c, "INSERT INTO intents(usr, k, bike) VALUES (?, ?, ?) ON CONFLICT DO NOTHING", user, key, bike);
        long id = one(c, "SELECT id FROM intents WHERE usr = ? AND k = ?", user, key);
        if (first == 1) {
            int got = write(c, "UPDATE bikes SET held = ?, v = v + 1 WHERE bike = ? AND held IS NULL", id, bike);
            write(c, "UPDATE intents SET decision = ? WHERE id = ?", got == 1 ? "R" + id : "이미 확보된 자전거", id);
        }
        return one(c, "SELECT decision FROM intents WHERE id = ?", id);
    }
    // #endregion

    static String press(String body) throws InterruptedException {
        try {
            var r = app.send(HttpRequest.newBuilder(rent).timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() + " " + r.body();
        } catch (IOException noAnswer) { return "응답을 받지 못했습니다"; }
    }
    static String inDb(String bike) throws Exception {
        try (var c = open()) {
            String row = rows(c, "SELECT coalesce('R' || held, '비어 있음'), 'v' || v FROM bikes WHERE bike = ?", bike).getFirst();
            return row.replace(" | ", ", ");
        }
    }

    public static void main(String[] args) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS bikes, intents;
                CREATE TABLE intents(id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, usr text, k text, bike text, decision text, UNIQUE (usr, k));
                CREATE TABLE bikes(bike text PRIMARY KEY, held bigint, v int NOT NULL DEFAULT 7);
                INSERT INTO bikes(bike) VALUES ('B17'), ('B18');
                """);
        }
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/rent", TwoCuts::handle);
        server.start();
        rent = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/rent");

        say("[커밋한 뒤에 끊김: B17]");
        say("  앱 화면      %s", press("U1 K1 B17 커밋후"));
        say("  DB의 B17     %s", inDb("B17"));
        say("  같은 K1로    %s", press("U1 K1 B17 정상"));
        say("  DB의 B17     %s", inDb("B17"));
        say("[커밋하기 전에 끊김: B18]");
        say("  앱 화면      %s", press("U2 K1 B18 커밋전"));
        say("  DB의 B18     %s", inDb("B18"));
        say("  같은 K1로    %s", press("U2 K1 B18 정상"));
        say("  DB의 B18     %s", inDb("B18"));
        say("[누를 때마다 새 키를 만드는 앱: B17]");
        say("  U1이 K2로    %s", press("U1 K2 B17 정상"));
        server.stop(0);
    }
}
