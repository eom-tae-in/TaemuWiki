package ch25;

import static lab.Lab.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.concurrent.atomic.AtomicBoolean;
import lab.*;
import lab.Rewards.Event;

/** DB는 커밋했는데 "됐어요"라는 답이 사라져요. 예외를 받은 뒤 같은 사건을 다시 처리하면 어떻게 되는지 봐요. */
public class CommitUnknown {
    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("unknown", "rewards"); var door = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            var cut = new AtomicBoolean(true);
            daemon(() -> { while (true) serve(door.accept(), cut); });
            var event = Event.of("A", "R1", "E1", 200, 0);
            String url = Pg.URL.replaceFirst(":\\d+/", ":" + door.getLocalPort() + "/") + "&sslmode=disable&currentSchema=" + pg.schema;
            for (int n = 1; n <= 2; n++) {
                // #region again
                try (var db = DriverManager.getConnection(url)) {
                    db.setAutoCommit(false);
                    String result = Rewards.apply(db, event);
                    db.commit();
                    say("%d번째 처리 → %s", n, result);
                } catch (SQLException e) {
                    say("%d번째 처리 → 예외 %s. 됐는지 몰라요. 위치를 저장하지 않아요", n, e.getSQLState());
                }
                // #endregion
                say("  다른 연결로 본 원장: %d건", pg.number("SELECT count(*) FROM payout"));
            }
        }
    }

    /** 손님이 COMMIT을 보내면 DB에는 전하고, 답은 버리고 끊어요. 한 번만요. */
    static void serve(Socket client, AtomicBoolean cut) throws Exception {
        var server = new Socket(InetAddress.getLoopbackAddress(), Integer.parseInt(System.getenv("PG_PORT")));
        var silent = new AtomicBoolean();
        daemon(() -> pump(client, server, chunk -> { if (chunk.contains("COMMIT") && cut.getAndSet(false)) silent.set(true); return true; }));
        daemon(() -> pump(server, client, chunk -> { if (silent.get()) client.close(); return !silent.get(); }));
    }
    interface Gate { boolean pass(String chunk) throws IOException; }
    static void pump(Socket from, Socket to, Gate gate) throws IOException {
        var buffer = new byte[65536]; int n;
        while ((n = from.getInputStream().read(buffer)) > 0) if (gate.pass(new String(buffer, 0, n, StandardCharsets.ISO_8859_1))) to.getOutputStream().write(buffer, 0, n);
        to.close();
    }
    interface Job { void run() throws Exception; }
    static void daemon(Job job) { var t = new Thread(() -> { try { job.run(); } catch (Exception closed) { } }); t.setDaemon(true); t.start(); }
}
