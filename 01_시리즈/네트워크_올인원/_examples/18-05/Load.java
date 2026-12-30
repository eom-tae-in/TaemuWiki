import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** 손님 여럿이 미리 연결해 두고 한꺼번에 한 번씩 부탁해요.  Load.java 경로 손님수 */
class Load {
    public static void main(String[] args) throws Exception {
        String path = args[0]; int n = Integer.parseInt(args[1]); var ms = new ConcurrentLinkedQueue<Long>(); var bad = new ConcurrentLinkedQueue<String>();
        long pid = ProcessHandle.allProcesses().filter(p -> p.info().arguments().map(a -> String.join(" ", a).contains("app.jar")).orElse(false)).findFirst().get().pid();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 300; i++) call(open(), path.replaceAll("ms=\\d+", "ms=1"));                        // 몸풀기
            var line = new Socket[n]; for (int i = 0; i < n; i++) line[i] = open();
            long t = System.nanoTime(); int most = 0;
            for (var one : line) ex.submit(() -> { long s = System.nanoTime(); try { call(one, path); ms.add((System.nanoTime() - s) / 1_000_000); } catch (Exception e) { bad.add(e.toString()); } });
            while (ms.size() + bad.size() < n) { most = Math.max(most, status(pid, "Threads:")); Thread.sleep(20); }
            var a = new ArrayList<>(ms); Collections.sort(a);
            System.out.printf("%-16s 손님 %,d명  모두 끝남 %,6dms  중간 %,6dms  가장 느림 %,6dms  실패 %d  스레드 최대 %,d개  메모리 %dMB%n", path, n, (System.nanoTime() - t) / 1_000_000,
                a.get(a.size() / 2), a.getLast(), bad.size(), most, status(pid, "VmRSS:") / 1000);
        }
    }
    static Socket open() throws Exception { return new Socket("127.0.0.1", 8080); }
    static void call(Socket s, String path) throws Exception {
        try (s) { s.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: a\r\nConnection: close\r\n\r\n").getBytes());
            if (!new String(s.getInputStream().readAllBytes()).startsWith("HTTP/1.1 200")) throw new Exception("not 200"); }
    }
    static int status(long pid, String key) throws Exception {
        for (String l : java.nio.file.Files.readAllLines(java.nio.file.Path.of("/proc/" + pid + "/status"))) if (l.startsWith(key)) return Integer.parseInt(l.replaceAll("\\D", ""));
        return 0;
    }
}
