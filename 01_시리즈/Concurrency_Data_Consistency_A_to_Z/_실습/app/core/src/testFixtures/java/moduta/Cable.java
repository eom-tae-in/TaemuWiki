package moduta;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** 앱과 DB 사이의 전선. 평소에는 그대로 흘려보내고, 시키면 COMMIT이 지나가는 순간에 진짜 연결을 끊어요. */
public class Cable implements AutoCloseable {
    public enum Cut { NONE, BEFORE_COMMIT, AFTER_COMMIT }
    private final ServerSocket server; private final int dbPort; private final String dbHost;
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private volatile Cut next = Cut.NONE;
    private volatile CountDownLatch cut = new CountDownLatch(1);

    public Cable(String dbHost, int dbPort) throws IOException {
        this.dbHost = dbHost; this.dbPort = dbPort;
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        workers.submit(() -> { while (true) { var app = server.accept(); workers.submit(() -> { carry(app); return null; }); } });
    }
    public int port() { return server.getLocalPort(); }
    /** 다음 COMMIT 하나에서 끊어요. */
    public void cutNext(Cut when) { next = when; }
    /** 정말 끊겼는지 기다렸다가, 다음에 쓸 신호로 바꿔 둬요. */
    public boolean wasCut() throws InterruptedException {
        boolean done = cut.await(5, TimeUnit.SECONDS); cut = new CountDownLatch(1); return done;
    }

    private void carry(Socket app) throws IOException {
        var db = new Socket(dbHost, dbPort); app.setTcpNoDelay(true); db.setTcpNoDelay(true);
        var state = new Object() { volatile boolean dropAnswer; };
        workers.submit(() -> {                                    // DB → 앱
            try (app; db) {
                var in = db.getInputStream(); var out = app.getOutputStream(); byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    if (state.dropAnswer) { cut.countDown(); return null; }     // DB는 커밋했다고 답했지만, 앱에는 안 전해요
                    out.write(buffer, 0, n);
                }
            } catch (SocketException e) { }
            return null;
        });
        // #region carry
        try (app; db) {                                           // 앱 → DB
            var in = app.getInputStream(); var out = db.getOutputStream();
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) {
                if (next != Cut.NONE && isCommit(buffer, n)) {
                    Cut when = next; next = Cut.NONE;
                    if (when == Cut.BEFORE_COMMIT) {              // 전하지 않고 끊기
                        cut.countDown();                          // 기록
                        return;
                    }
                    state.dropAnswer = true;                      // 전하고, 답을 버리기
                }
                out.write(buffer, 0, n);
            }
        } catch (SocketException e) { }
        // #endregion
    }
    private static boolean isCommit(byte[] bytes, int n) {
        String s = new String(bytes, 0, n, StandardCharsets.ISO_8859_1).toUpperCase(Locale.ROOT);
        int i = s.indexOf("COMMIT"); return i >= 0 && !s.contains("AUTOCOMMIT");
    }
    @Override public void close() throws IOException { server.close(); workers.shutdownNow(); }
}
