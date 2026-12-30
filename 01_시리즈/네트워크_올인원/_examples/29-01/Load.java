import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 가게 서버에 부하를 주고 걸린 시간을 재요.
    java Load.java open rate=200 sec=8        1초에 200번, 앞의 답을 기다리지 않고 보내요(도착은 무작위. even=1이면 고르게)
    java Load.java closed users=50 think=0 sec=8   50명이 답을 받고 think밀리초 쉬었다가 다음 것을 보내요
    java Load.java join 파일 파일 …                 out=파일로 남긴 시간을 합쳐서 다시 봐요
    더 정할 것: port=8080 warm=1(재지 않고 버리는 초) timeout=0(밀리초) retry=0 fan=1(한 번에 함께 부르는 수. 가장 늦은 답까지 기다려요) path=/ each=1(보낸 초마다 성공한 수도 봐요)
    budget=0.1(새 요청의 10%까지만 다시 보내요) stall=2:3000(2초째에 서버를 3초 멈춰요) */
class Load {
    static final Map<String, String> O = new HashMap<>(Map.of("rate", "100", "users", "10", "think", "0", "sec", "8", "port", "8080", "warm", "1", "timeout", "0", "retry", "0", "fan", "1"));
    static final ConcurrentLinkedDeque<Conn> IDLE = new ConcurrentLinkedDeque<>();
    static final ConcurrentLinkedQueue<double[]> SEEN = new ConcurrentLinkedQueue<>();       // {언제 보내려 했나(초), 걸린 시간(ms), 상태 코드}
    static final ConcurrentLinkedQueue<Long> WHEN = new ConcurrentLinkedQueue<>();           // 보낸 순간. 다시 보낸 것도 세요
    static double spare = 10;                                                                // budget의 저금통
    static synchronized boolean allow(double add) { if (!O.containsKey("budget")) return true; if (add > 0) { spare = Math.min(10, spare + add); return true; } if (spare < 1) return false; spare--; return true; }
    static final AtomicLong SENT = new AtomicLong(), OPENED = new AtomicLong();
    static double num(String k) { return Double.parseDouble(O.get(k)); }

    static class Conn {
        final Socket s = new Socket(); final InputStream in; final OutputStream out;
        Conn() throws IOException { s.connect(new InetSocketAddress("127.0.0.1", (int) num("port")), 5000); s.setTcpNoDelay(true); s.setSoTimeout((int) num("timeout")); in = new BufferedInputStream(s.getInputStream()); out = s.getOutputStream(); OPENED.incrementAndGet(); }
        String line() throws IOException { var b = new StringBuilder(); for (int c; (c = in.read()) != '\n'; ) { if (c < 0) throw new EOFException(); if (c != '\r') b.append((char) c); } return b.toString(); }
        int call() throws IOException {
            out.write(("GET " + O.getOrDefault("path", "/") + " HTTP/1.1\r\nHost: shop\r\n\r\n").getBytes()); int code = Integer.parseInt(line().split(" ")[1]), len = 0;
            for (String h; !(h = line()).isEmpty(); ) if (h.startsWith("Content-Length: ")) len = Integer.parseInt(h.substring(16));
            in.readNBytes(len); return code;
        }
    }

    static int once(ConcurrentLinkedDeque<Conn> idle) {
        SENT.incrementAndGet(); WHEN.add(System.nanoTime()); Conn c = idle.pollFirst();
        try { if (c == null) c = new Conn(); int code = c.call(); idle.addFirst(c); return code; }
        catch (IOException e) { try { if (c != null) c.s.close(); } catch (IOException x) { } return 0; }
    }

    static int tries(ConcurrentLinkedDeque<Conn> idle) { int code = 0; allow(O.containsKey("budget") ? num("budget") : 1); for (int k = 0; k <= num("retry") && (k == 0 || allow(0)); k++) if ((code = once(idle)) == 200) break; return code; }

    static void ask(long start, long meant, ConcurrentLinkedDeque<Conn> idle) throws Exception {
        int code, fan = (int) num("fan");
        if (fan == 1) code = tries(idle);
        else { var parts = new ArrayList<FutureTask<Integer>>(); for (int k = 0; k < fan; k++) { var f = new FutureTask<>(() -> tries(idle)); parts.add(f); Thread.ofVirtual().start(f); } code = 200; for (var f : parts) if (f.get() != 200) code = 0; }
        SEEN.add(new double[] {(meant - start) / 1e9, (System.nanoTime() - meant) / 1e6, code});
    }

    static void until(long t) throws InterruptedException { long left = t - System.nanoTime(); if (left > 0) Thread.sleep(java.time.Duration.ofNanos(left)); }

    public static void main(String[] a) throws Exception {
        if (a[0].equals("join")) { var v = new ArrayList<double[]>(); for (int k = 1; k < a.length; k++) for (String l : java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[k]))) v.add(new double[] {0, Double.parseDouble(l), 200}); report(v, 0); return; }
        for (int k = 1; k < a.length; k++) { var p = a[k].split("=", 2); O.put(p[0], p[1]); }
        double warm = num("warm"), all = warm + num("sec"); long start = System.nanoTime() + 100_000_000L; var r = new Random(1);
        var ours = new String[1]; var asks = new FutureTask<Object>(() -> { until(start + (long) (warm * 1e9)); word("/reset"); until(start + (long) (all * 1e9)); return ours[0] = word("/stat"); }); Thread.ofVirtual().start(asks);
        if (O.containsKey("stall")) { var p = O.get("stall").split(":"); Thread.ofVirtual().start(() -> { try { until(start + (long) ((warm + Double.parseDouble(p[0])) * 1e9)); word("/stall?ms=" + p[1]); } catch (InterruptedException e) { } }); }
        try (var many = Executors.newVirtualThreadPerTaskExecutor()) {
            if (a[0].equals("open")) for (double t = 0; t < all; t += O.containsKey("even") ? 1 / num("rate") : -Math.log(1 - r.nextDouble()) / num("rate")) { long meant = start + (long) (t * 1e9); until(meant); many.submit(() -> { ask(start, meant, IDLE); return null; }); }
            else for (int u = 0; u < num("users"); u++) many.submit(() -> { var mine = new ConcurrentLinkedDeque<Conn>(); until(start); while (System.nanoTime() < start + all * 1e9) { ask(start, System.nanoTime(), mine); if (num("think") > 0) Thread.sleep((long) num("think")); } return null; });
        }
        asks.get(); var kept = SEEN.stream().filter(x -> x[0] >= warm).toList(); report(kept, num("sec"));
        if (O.containsKey("each")) { var per = new int[(int) num("sec")]; for (var x : kept) if (x[2] == 200) per[Math.min(per.length - 1, (int) (x[0] - warm))]++; System.out.println("초마다 성공: " + Arrays.toString(per));
            if (num("retry") > 0) { var sent = new int[per.length]; for (long t : WHEN) { double at = (t - start) / 1e9 - warm; if (at >= 0 && at < sent.length) sent[(int) at]++; } System.out.println("초마다 보냄: " + Arrays.toString(sent)); } }
        if (ours[0] != null) System.out.print("서버: 열린 연결 " + OPENED.get() + "개, " + ours[0].split("\n")[1] + "\n");
        if (O.containsKey("out")) java.nio.file.Files.write(java.nio.file.Path.of(O.get("out")), kept.stream().filter(x -> x[2] == 200).map(x -> String.format("%.2f", x[1])).toList());
    }

    static String word(String path) { try (var in = URI.create("http://127.0.0.1:" + (int) num("port") + path).toURL().openStream()) { return new String(in.readAllBytes(), "UTF-8"); } catch (IOException e) { return null; } }

    static double at(double[] v, double p) { return v[Math.min(v.length - 1, (int) Math.ceil(p / 100 * v.length) - 1)]; }

    static void report(List<double[]> all, double sec) {
        double[] v = all.stream().filter(x -> x[2] == 200).mapToDouble(x -> x[1]).sorted().toArray(); long bad = all.size() - v.length;
        if (sec == 0) System.out.printf("모두 %d개%n", v.length); else System.out.printf("1초에 %.1f개 성공, 실패 %d개%s%n", v.length / sec, bad, num("retry") > 0 ? ", 다시 보낸 것까지 모두 " + SENT.get() + "번" : ""); if (v.length == 0) return;
        System.out.printf("평균 %.0fms | P50 %.0f, P90 %.0f, P95 %.0f, P99 %.0f, P99.9 %.0f, 가장 느린 것 %.0fms%n", Arrays.stream(v).average().orElse(0), at(v, 50), at(v, 90), at(v, 95), at(v, 99), at(v, 99.9), v[v.length - 1]);
    }
}
