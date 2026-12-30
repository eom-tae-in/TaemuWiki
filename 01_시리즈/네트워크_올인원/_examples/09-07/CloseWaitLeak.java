import java.io.*;
import java.net.*;
import java.util.*;

/** 상대가 끝냈는데 close를 부르지 않는 서버예요. CLOSE_WAIT가 쌓이는 모습을 봐요. 사용: CloseWaitLeak leak|fixed */
public class CloseWaitLeak {
    static final List<Socket> forgotten = Collections.synchronizedList(new ArrayList<>());   // GC가 대신 닫지 못하게 붙잡아 둬요. 실제로는 캐시나 목록에 남은 소켓이에요

    public static void main(String[] a) throws Exception {
        boolean leak = a[0].equals("leak");
        var lo = InetAddress.getLoopbackAddress();
        var listen = new ServerSocket(9700, 50, lo);
        Thread.ofVirtual().start(() -> {
            try { while (true) { var s = listen.accept(); if (leak) handleLeak(s); else handleFixed(s); } }
            catch (IOException e) { System.out.println(e); }
        });
        for (int i = 0; i < 20; i++) try (var c = new Socket(lo, 9700)) { c.getOutputStream().write('x'); }     // 클라이언트는 제대로 닫아요
        Thread.sleep(500);
        System.out.println(a[0] + ": " + states());
    }

    static void handleLeak(Socket s) throws IOException {
        s.getInputStream().read();
        if (s.getInputStream().read() < 0) forgotten.add(s);       // 상대가 끝냈다는 것을 알았지만 close를 잊었어요
    }

    static void handleFixed(Socket s) throws IOException {
        try (s) {                                                   // 어떤 길로 나가도 닫아요
            s.getInputStream().read();
            s.getInputStream().read();
        }
    }

    /** /proc/net/tcp6의 넷째 칸이 상태예요. 06=TIME_WAIT, 08=CLOSE_WAIT, 05=FIN_WAIT2, 01=ESTABLISHED */
    static Map<String, Integer> states() throws IOException {
        var names = Map.of("01", "ESTABLISHED", "05", "FIN_WAIT_2", "06", "TIME_WAIT", "08", "CLOSE_WAIT", "0A", "LISTEN");
        var count = new TreeMap<String, Integer>();
        for (var f : List.of("/proc/net/tcp", "/proc/net/tcp6")) {
            if (!new File(f).exists()) continue;
            try (var in = new BufferedReader(new FileReader(f))) {
                in.readLine();
                for (String l; (l = in.readLine()) != null; ) {
                    var c = l.trim().split("\\s+");
                    if (c[1].endsWith(":25E4") || c[2].endsWith(":25E4")) count.merge(names.getOrDefault(c[3], c[3]), 1, Integer::sum);   // 25E4 = 9700
                }
            }
        }
        return count;
    }
}
