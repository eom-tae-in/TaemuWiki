import java.io.InputStream;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** 응답을 기다리는 스레드가 많은 경우와, 계산하는 스레드가 많은 경우를 나란히 잰다. */
public class WaitVsBusy {
    // region measure
    /** 운영체제가 보는 스레드 상태: R=실행 중이거나 실행을 기다림, S=사건을 기다리며 잠듦 */
    static Map<String, Long> osStates(String prefix) throws Exception {
        try (Stream<Path> tasks = Files.list(Path.of("/proc/self/task"))) {
            return tasks.map(p -> { try { return Files.readString(p.resolve("stat")); } catch (Exception e) { return ""; } })
                    .filter(s -> s.contains("(" + prefix))
                    .collect(Collectors.groupingBy(s -> s.substring(s.lastIndexOf(')') + 2, s.lastIndexOf(')') + 3), TreeMap::new, Collectors.counting()));
        }
    }
    static double cpuSeconds() { return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toMillis() / 1000.0; }

    static void observe(String title, String prefix, List<Thread> threads) throws Exception {
        Thread.sleep(300);
        double cpu0 = cpuSeconds(); long t0 = System.nanoTime();
        Thread.sleep(2000);
        double wall = (System.nanoTime() - t0) / 1e9, cpu = cpuSeconds() - cpu0;
        System.out.println(title);
        System.out.printf("  2초 동안 쓴 CPU 시간 %.2f초 → CPU %d개 중 평균 %.2f개를 사용%n", cpu, Runtime.getRuntime().availableProcessors(), cpu / wall);
        System.out.println("  JVM이 말하는 상태 " + threads.stream().collect(Collectors.groupingBy(Thread::getState, TreeMap::new, Collectors.counting())));
        System.out.println("  OS가 말하는 상태  " + osStates(prefix));
    }
    // endregion

    static volatile boolean stop = false;

    public static void main(String[] args) throws Exception {
        // 연결은 받지만 끝까지 답하지 않는 서버
        try (ServerSocket silent = new ServerSocket(0, 500, InetAddress.getLoopbackAddress())) {
            List<Thread> waiting = new ArrayList<>(); List<Socket> sockets = Collections.synchronizedList(new ArrayList<>());
            for (int i = 0; i < 200; i++) waiting.add(Thread.ofPlatform().name("wait-" + i).daemon().start(() -> {
                try { Socket s = new Socket(silent.getInetAddress(), silent.getLocalPort()); sockets.add(s); InputStream in = s.getInputStream(); in.read(); } catch (Exception e) { }
            }));
            observe("[응답을 기다리는 스레드 200개]", "wait-", waiting);
            for (Socket s : sockets) s.close();
        }
        List<Thread> busy = new ArrayList<>();
        for (int i = 0; i < 8; i++) busy.add(Thread.ofPlatform().name("busy-" + i).daemon().start(() -> { long x = 0; while (!stop) x = x * 31 + 7; if (x == 1) System.out.println(); }));
        observe("[계산만 하는 스레드 8개]", "busy-", busy);
        stop = true;
    }
}
