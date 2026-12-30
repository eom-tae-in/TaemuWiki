import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

/** 일하는 자리의 수와 한 번에 걸리는 시간을 정할 수 있는 작은 가게 서버예요. PART 29의 실습에서 써요.
    java Shop.java [포트]
    GET /        일을 하나 해요. 자리가 없으면 줄을 서요. 줄이 넘치면 503
    GET /set?workers=20&work=fixed:50&line=100000&lock=0     work는 fixed:밀리초, exp:평균, mix:보통,느림,느릴 확률
             late=1000 이보다 오래 기다린 것은 일하지 않고 돌려보내요(0이면 안 해요)   newest=1 늦게 온 것부터 해요
    GET /stall?ms=3000   그동안 하던 일을 모두 멈춰요(잠깐의 장애)   GET /reset   세던 것을 0으로   GET /stat   센 것을 봐요 */
class Shop {
    static final Random R = new Random(29);
    static volatile String[] work = {"fixed", "50"};
    static volatile int line = 100_000;                 // 줄의 길이
    static volatile double late = 0;                     // 이보다 오래 줄을 섰으면 일하지 않아요(밀리초)
    static volatile boolean newest = false;              // 늦게 온 것부터 할까
    static volatile double lock = 0;                     // 한 번에 하나만 할 수 있는 일(밀리초)
    static volatile long stop = System.nanoTime();       // 이때까지는 모두 멈춰 있어요
    static final ReentrantLock ONE = new ReentrantLock();
    static ThreadPoolExecutor pool = pool(20);

    // 센 것. 안에 있는 요청의 수를 시간으로 곱해 더해 두면, 나중에 시간으로 나눠 평균이 나와요
    static int inside, busy, most;
    static long arrived, done, refused, since = System.nanoTime(), last = since;
    static double insideArea, busyArea, stayed;

    static synchronized void tick(int dInside, int dBusy) {
        long now = System.nanoTime(); insideArea += (double) inside * (now - last); busyArea += (double) busy * (now - last); last = now;
        inside += dInside; busy += dBusy; most = Math.max(most, inside);
    }

    static ThreadPoolExecutor pool(int n) { return new ThreadPoolExecutor(n, n, 0, TimeUnit.SECONDS, new LinkedBlockingDeque<>() { public boolean offer(Runnable r) { return newest ? offerFirst(r) : offerLast(r); } }); }

    static double cost() {
        var w = work;
        double[] v = Arrays.stream(w[1].split(",")).mapToDouble(Double::parseDouble).toArray();
        synchronized (R) { return switch (w[0]) { case "exp" -> -v[0] * Math.log(1 - R.nextDouble()); case "mix" -> R.nextDouble() < v[2] ? v[1] : v[0]; default -> v[0]; }; }
    }

    static void rest(double ms) throws InterruptedException { if (ms > 0) Thread.sleep(java.time.Duration.ofNanos((long) (ms * 1e6))); }

    static int serve() throws Exception {
        synchronized (Shop.class) { arrived++; if (pool.getQueue().size() >= line) { refused++; return 503; } }
        long came = System.nanoTime(); tick(1, 0);
        boolean did = pool.submit(() -> {
            if (late > 0 && System.nanoTime() - came > late * 1e6) return false;
            tick(0, 1);
            try { rest((stop - System.nanoTime()) / 1e6); rest(cost()); if (lock > 0) { ONE.lock(); try { rest(lock); } finally { ONE.unlock(); } } } finally { tick(0, -1); }
            return true;
        }).get();
        tick(-1, 0); if (!did) { synchronized (Shop.class) { refused++; } return 503; }
        synchronized (Shop.class) { done++; stayed += (System.nanoTime() - came) / 1e6; }
        return 200;
    }

    static synchronized String stat() {
        tick(0, 0); double t = last - since;
        return String.format("끝낸 요청 %d개, 1초에 %.1f개, 거절 %d개%n안에 있던 요청 평균 %.1f개(가장 많을 때 %d개), 머문 시간 평균 %.1fms, 자리를 쓴 비율 %.0f%%%n",
                done, done / t * 1e9, refused, insideArea / t, most, done == 0 ? 0 : stayed / done, 100 * busyArea / t / pool.getMaximumPoolSize());
    }

    static synchronized void reset() { tick(0, 0); arrived = done = refused = 0; insideArea = busyArea = stayed = 0; most = inside; since = last; }

    static String set(String q) throws InterruptedException {
        for (int k = 0; k < 200 && inside > 0; k++) Thread.sleep(50);      // 앞의 실험에서 남은 줄이 다 빠질 때까지 기다려요
        for (String kv : q.split("&")) {
            String[] p = kv.split("=", 2);
            switch (p[0]) {
                case "workers" -> { int n = Integer.parseInt(p[1]); if (n > pool.getMaximumPoolSize()) { pool.setMaximumPoolSize(n); pool.setCorePoolSize(n); } else { pool.setCorePoolSize(n); pool.setMaximumPoolSize(n); } }
                case "work" -> work = p[1].split(":"); case "line" -> line = Integer.parseInt(p[1]); case "lock" -> lock = Double.parseDouble(p[1]);
                case "late" -> late = Double.parseDouble(p[1]); case "newest" -> newest = p[1].equals("1"); default -> { }
            }
        }
        synchronized (R) { R.setSeed(29); }                                    // 다시 돌려도 같은 차례로 걸리게 해요
        reset(); return "자리 " + pool.getMaximumPoolSize() + "개, 한 번에 " + String.join(" ", work) + "ms, 줄 " + line + (lock > 0 ? ", 혼자 하는 일 " + lock + "ms" : "") + "\n";
    }

    static void talk(Socket s) {
        try (s; var in = new BufferedReader(new InputStreamReader(s.getInputStream())); var out = s.getOutputStream()) {
            s.setTcpNoDelay(true);
            for (String first; (first = in.readLine()) != null; ) {
                boolean close = false; for (String h; (h = in.readLine()) != null && !h.isEmpty(); ) close |= h.equalsIgnoreCase("Connection: close");
                String path = first.split(" ")[1], body = "ok\n"; int code = 200;
                if (path.startsWith("/set?")) body = set(path.substring(5)); else if (path.startsWith("/stall?ms=")) { stop = System.nanoTime() + Long.parseLong(path.substring(10)) * 1_000_000; body = ""; } else if (path.equals("/reset")) { reset(); body = ""; } else if (path.equals("/stat")) body = stat(); else code = serve();
                byte[] b = body.getBytes("UTF-8");
                out.write(("HTTP/1.1 " + code + (code == 200 ? " OK" : " Service Unavailable") + "\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + b.length + "\r\n\r\n").getBytes()); out.write(b); out.flush();
                if (close) return;
            }
        } catch (Exception e) { }
    }

    public static void main(String[] a) throws Exception {
        try (var door = new ServerSocket(a.length > 0 ? Integer.parseInt(a[0]) : 8080, 4096)) { while (true) { var s = door.accept(); Thread.ofVirtual().start(() -> talk(s)); } }
    }
}
