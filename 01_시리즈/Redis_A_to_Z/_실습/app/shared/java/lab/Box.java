package lab;

import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.function.BooleanSupplier;

import static lab.Lab.*;

/** 컨테이너 하나 안에 Redis 프로세스를 여러 개 켜요. 안팎의 포트 번호가 같아서, 서버가 알려 주는 주소로 앱이 바로 갈 수 있어요. */
public final class Box implements AutoCloseable {
    public final int[] ports; final String id;
    public Box(int count) {
        ports = free(count);
        var cmd = new ArrayList<>(List.of("docker", "run", "-d", "--rm", "--init", "--entrypoint", "sleep"));
        for (int p : ports) cmd.addAll(List.of("-p", "127.0.0.1:" + p + ":" + p));
        cmd.addAll(List.of(IMAGE, "infinity")); id = sh(cmd.toArray(String[]::new)).strip();
    }
    /** 비어 있는 포트. 클러스터는 여기에 10,000을 더한 포트도 써서 낮은 번호에서 골라요. */
    private static int[] free(int n) {
        var random = new Random(); var held = new ArrayList<ServerSocket>(); int[] found = new int[n];
        for (int i = 0; i < n; ) {
            try { var s = new ServerSocket(20_000 + random.nextInt(10_000), 1, InetAddress.getLoopbackAddress()); held.add(s); found[i++] = s.getLocalPort(); }
            catch (IOException used) { /* 다른 번호로 */ }
        }
        for (var s : held) try { s.close(); } catch (IOException ignored) { }
        return found;
    }
    public String run(String... args) { return sh(with(new String[]{"docker", "exec", id}, args)).strip(); }
    public void detached(String... args) { sh(with(new String[]{"docker", "exec", "-d", id}, args)); }
    public void redis(int port, String... options) {
        run("mkdir", "-p", "/tmp/" + port);
        detached(with(new String[]{"redis-server", "--port", "" + port, "--save", "", "--appendonly", "no", "--protected-mode", "no", "--dir", "/tmp/" + port,
                "--repl-diskless-sync-delay", "0", "--pidfile", "/tmp/" + port + ".pid", "--logfile", "/tmp/" + port + ".log"}, options));
        waitFor(() -> cli(port, "PING").equals("PONG"), port + "번이 켜져요");
    }
    public String cli(int port, String... args) { return run(with(new String[]{"redis-cli", "-p", "" + port}, args)); }
    /** KILL은 갑자기 죽이기, STOP과 CONT는 얼리고 풀기예요. */
    public void signal(int port, String sig) { run("sh", "-c", "kill -" + sig + " $(cat /tmp/" + port + ".pid)"); }

    static String[] with(String[] a, String... b) { var l = new ArrayList<>(List.of(a)); l.addAll(List.of(b)); return l.toArray(String[]::new); }
    public static void waitFor(BooleanSupplier ok, String what) {
        for (int i = 0; i < 600; i++) { if (ok.getAsBoolean()) return; pause(50); }
        throw new IllegalStateException("30초 안에 되지 않았어요: " + what);
    }
    @Override public void close() { sh("docker", "rm", "-f", id); }
}
