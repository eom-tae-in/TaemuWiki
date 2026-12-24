package moduta;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 시험할 설계 하나. 두 대로 띄우면 둘째는 진짜로 다른 프로세스이고, 요청은 번갈아 가요. */
class Design extends Service {
    static final Map<String, String> NAMES = new LinkedHashMap<>();
    static {
        NAMES.put("local-lock", "서버 안 자물쇠"); NAMES.put("conditional", "조건부 UPDATE"); NAMES.put("version", "@Version");
        NAMES.put("locking", "먼저 잠금"); NAMES.put("reserve", "예약"); NAMES.put("adopted", "고른 설계(Kotlin)");
    }
    private final AtomicInteger turn = new AtomicInteger(); private Process second; private String secondUrl; private ServerSocket gate;

    Design(String db, String approver, int servers) throws Exception {
        super(db, approver.equals("reserve") ? "conditional" : approver, options(approver));
        if (servers == 2) startSecond(approver);
    }
    static String[] options(String approver) { return approver.equals("reserve") ? new String[]{"--moduta.flow=reserve", "--moduta.lease-seconds=1"} : new String[0]; }

    @Override String target() { return second == null || turn.getAndIncrement() % 2 == 0 ? url : secondUrl; }

    @Override void reset() throws Exception {
        if (turn != null) turn.set(0); BeforeUpdate.then = () -> { };
        for (String s : Files.readString(Path.of(System.getProperty("moduta.sql"), "device.sql")).replaceAll("(?m)--.*$", "").split(";\\s*(\\n|$)")) if (!s.isBlank()) jdbc.sql(s.strip()).update();
        super.reset();
    }
    private void startSecond(String approver) throws Exception {
        gate = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.startVirtualThread(() -> { while (true) try { var s = gate.accept(); Thread.startVirtualThread(() -> answer(s)); } catch (IOException closed) { return; } });
        int port; try (var free = new ServerSocket(0)) { port = free.getLocalPort(); }
        secondUrl = "http://127.0.0.1:" + port;
        var command = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-Xmx300m", "-Dmoduta.gate=" + gate.getLocalPort(), "-cp", System.getProperty("java.class.path"), "moduta.SecondServer",
                "--spring.profiles.active=" + db, "--server.port=" + port, "--logging.level.root=off", "--moduta.approver=" + (approver.equals("reserve") ? "conditional" : approver)));
        command.addAll(List.of(options(approver)));
        second = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        for (int i = 0; i < 300; i++) try (var s = new Socket()) { s.connect(new InetSocketAddress("127.0.0.1", port), 100); return; } catch (IOException e) { Thread.sleep(100); }
        throw new IllegalStateException("둘째 서버가 뜨지 않았어요");
    }
    /** 둘째 서버가 멈춘 자리에서 할 일을 여기서 해요. 그래서 두 서버의 순서를 한곳에서 정할 수 있어요. */
    private static void answer(Socket s) {
        try (s) {
            var w = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8")).readLine().split(" ");
            if (w[0].equals("update")) BeforeUpdate.then.run(); else Hooks.beforeAttempt.accept(new Approve(w[1], w[2], w[3], w[4]));
            s.getOutputStream().write("go\n".getBytes());
        } catch (IOException e) { /* 서버가 닫힘 */ }
    }
    @Override public void close() throws Exception { if (second != null) { second.destroyForcibly().waitFor(); gate.close(); } super.close(); }
}
