import java.io.*;
import java.lang.management.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;
import javax.management.*;
import javax.management.openmbean.CompositeData;
import javax.management.remote.*;
import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.net.httpserver.HttpServer;

/**
 * 18-09 JMX와 운영 모니터링 — ① 플랫폼 MBean 둘러보기, ② 직접 만든 MBean, ③ 다른 JVM에 원격 JMX로 붙어 읽고·부르고·알림 받기,
 * ④ GC 알림으로 GC마다 멈춤 시간 받기, ⑤ MXBean 호출 비용, ⑥ Prometheus 형식으로 내보내기(직접 만든 /metrics).
 *   javac -d out JmxLab.java && java -Dstdout.encoding=UTF-8 -cp out JmxLab
 */
public class JmxLab {
    // ---------------- ② 직접 만든 MBean ----------------
    public interface OrderStatsMBean {
        long getOrders();
        double getAverageMillis();
        int getQueueSize();
        boolean isAcceptingOrders();
        void setAcceptingOrders(boolean on);
        String reset();
    }
    public static class OrderStats implements OrderStatsMBean {
        final AtomicLong orders = new AtomicLong(), nanos = new AtomicLong();
        final BlockingQueue<Integer> queue = new LinkedBlockingQueue<>();
        volatile boolean accepting = true;
        public long getOrders() { return orders.get(); }
        public double getAverageMillis() { long n = orders.get(); return n == 0 ? 0 : nanos.get() / 1e6 / n; }
        public int getQueueSize() { return queue.size(); }
        public boolean isAcceptingOrders() { return accepting; }
        public void setAcceptingOrders(boolean on) { accepting = on; }
        public String reset() { long n = orders.getAndSet(0); nanos.set(0); return "reset after " + n + " orders"; }
        void record(long ns) { orders.incrementAndGet(); nanos.addAndGet(ns); }
    }

    static volatile Object sink;

    // ---------------- 원격으로 붙을 대상 JVM ----------------
    static void target() throws Exception {
        OrderStats st = new OrderStats();
        ManagementFactory.getPlatformMBeanServer().registerMBean(st, new ObjectName("shop:type=OrderStats,name=main"));
        System.out.println("READY");
        Random r = new Random(7);
        while (true) {
            if (st.accepting) {
                long t = System.nanoTime();
                List<int[]> l = new ArrayList<>();
                for (int i = 0; i < 2000; i++) l.add(new int[64 + r.nextInt(64)]);
                sink = l;
                st.record(System.nanoTime() - t);
            } else Thread.sleep(1);
        }
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("target")) { target(); return; }

        System.out.println("① 플랫폼 MBean 서버 — 이 JVM에 처음부터 있는 MBean");
        MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
        Set<ObjectName> names = mbs.queryNames(null, null);
        System.out.printf("   MBean %d개 · 도메인별 %s%n", names.size(), names.stream().collect(Collectors.groupingBy(ObjectName::getDomain, TreeMap::new, Collectors.counting())));
        names.stream().filter(n -> n.getDomain().equals("java.lang")).map(ObjectName::toString).sorted().forEach(n -> System.out.println("     " + n));
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        ThreadMXBean th = ManagementFactory.getThreadMXBean();
        System.out.println("   힙: " + mem.getHeapMemoryUsage());
        System.out.println("   힙 밖(메타스페이스·코드 캐시 등): " + mem.getNonHeapMemoryUsage());
        System.out.printf("   CPU: 프로세스 %.0f%% · 기계 %.0f%% · CPU 수 %d · 컨테이너 메모리 %,d MB%n", os.getProcessCpuLoad() * 100, os.getCpuLoad() * 100, os.getAvailableProcessors(), os.getTotalMemorySize() >> 20);
        System.out.printf("   스레드: 지금 %d · 최대 %d · 데몬 %d · 지금까지 시작 %d%n", th.getThreadCount(), th.getPeakThreadCount(), th.getDaemonThreadCount(), th.getTotalStartedThreadCount());
        for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans()) System.out.printf("   GC '%s' 횟수 %d · 누적 %d ms · 영역 %s%n", g.getName(), g.getCollectionCount(), g.getCollectionTime(), Arrays.toString(g.getMemoryPoolNames()));
        for (BufferPoolMXBean b : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) System.out.printf("   버퍼 풀 '%s' %d개 · %,d B%n", b.getName(), b.getCount(), b.getMemoryUsed());

        System.out.println("\n② 직접 만든 MBean을 같은 JVM에 등록하고 이름으로 읽기");
        OrderStats mine = new OrderStats();
        ObjectName on = new ObjectName("shop:type=OrderStats,name=local");
        mbs.registerMBean(mine, on);
        mine.record(2_000_000); mine.record(4_000_000);
        MBeanInfo info = mbs.getMBeanInfo(on);
        System.out.println("   속성: " + Arrays.stream(info.getAttributes()).map(x -> x.getName() + (x.isWritable() ? "(쓰기)" : "") + ":" + x.getType()).toList());
        System.out.println("   동작: " + Arrays.stream(info.getOperations()).map(x -> x.getName() + "()→" + x.getReturnType()).toList());
        System.out.println("   getAttribute Orders=" + mbs.getAttribute(on, "Orders") + " AverageMillis=" + mbs.getAttribute(on, "AverageMillis"));

        System.out.println("\n③ 다른 JVM에 원격 JMX로 — 127.0.0.1에만, 인증 없이(실습용)");
        int port;
        try (ServerSocket s = new ServerSocket(0)) { port = s.getLocalPort(); }
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Dcom.sun.management.jmxremote.port=" + port, "-Dcom.sun.management.jmxremote.rmi.port=" + port,
                "-Dcom.sun.management.jmxremote.host=127.0.0.1", "-Dcom.sun.management.jmxremote.authenticate=false", "-Dcom.sun.management.jmxremote.ssl=false",
                "-Xmx256m", "-cp", System.getProperty("java.class.path"), "JmxLab", "target").redirectErrorStream(true).start();
        BufferedReader pr = new BufferedReader(new InputStreamReader(p.getInputStream()));
        String l;
        while ((l = pr.readLine()) != null && !l.equals("READY")) { }
        JMXServiceURL url = new JMXServiceURL("service:jmx:rmi:///jndi/rmi://127.0.0.1:" + port + "/jmxrmi");
        long t0 = System.nanoTime();
        try (JMXConnector c = JMXConnectorFactory.connect(url)) {
            System.out.printf("   연결 %s (%.0f ms)%n", url, (System.nanoTime() - t0) / 1e6);
            MBeanServerConnection conn = c.getMBeanServerConnection();
            System.out.println("   원격 MBean 수 " + conn.getMBeanCount() + " · 대상 JVM 이름 " + conn.getAttribute(new ObjectName("java.lang:type=Runtime"), "Name"));
            ObjectName remote = new ObjectName("shop:type=OrderStats,name=main");
            OrderStatsMBean proxy = JMX.newMBeanProxy(conn, remote, OrderStatsMBean.class);
            Thread.sleep(500);
            System.out.printf("   프록시로 읽기: Orders=%,d · AverageMillis=%.3f%n", proxy.getOrders(), proxy.getAverageMillis());
            CompositeData heap = (CompositeData) conn.getAttribute(new ObjectName("java.lang:type=Memory"), "HeapMemoryUsage");
            System.out.printf("   원격 힙 used=%,d committed=%,d max=%,d%n", (Long) heap.get("used"), (Long) heap.get("committed"), (Long) heap.get("max"));
            proxy.setAcceptingOrders(false);
            long o1 = proxy.getOrders(); Thread.sleep(300); long o2 = proxy.getOrders();
            System.out.printf("   setAcceptingOrders(false) 뒤 300 ms 동안 주문 증가 %d%n", o2 - o1);
            System.out.println("   reset() → " + conn.invoke(remote, "reset", null, null));
            proxy.setAcceptingOrders(true);

            System.out.println("\n④ GC 알림 — 원격 JVM의 GC마다 이벤트 받기");
            List<String> got = Collections.synchronizedList(new ArrayList<>());
            NotificationListener nl = (n, hb) -> {
                if (!n.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION)) return;
                var gi = GarbageCollectionNotificationInfo.from((CompositeData) n.getUserData());
                long before = gi.getGcInfo().getMemoryUsageBeforeGc().values().stream().mapToLong(MemoryUsage::getUsed).sum();
                long after = gi.getGcInfo().getMemoryUsageAfterGc().values().stream().mapToLong(MemoryUsage::getUsed).sum();
                got.add(String.format("#%d %s / %s / %s · %d ms · 사용 %,d → %,d KB", gi.getGcInfo().getId(), gi.getGcName(), gi.getGcAction(), gi.getGcCause(), gi.getGcInfo().getDuration(), before >> 10, after >> 10));
            };
            Set<ObjectName> gcs = conn.queryNames(new ObjectName("java.lang:type=GarbageCollector,*"), null);
            for (ObjectName g : gcs) conn.addNotificationListener(g, nl, null, null);
            Thread.sleep(1500);
            conn.invoke(new ObjectName("java.lang:type=Memory"), "gc", null, null);       // 원격으로 System.gc()
            Thread.sleep(800);
            System.out.printf("   GC 수집기 MBean %s · 1.5초 동안 알림 %d개, 처음 셋과 마지막:%n", gcs.stream().map(x -> x.getKeyProperty("name")).toList(), got.size());
            synchronized (got) {
                got.stream().limit(3).forEach(x -> System.out.println("     " + x));
                got.stream().skip(3).filter(x -> !x.contains("G1 Evacuation Pause")).forEach(x -> System.out.println("     … " + x));
            }
        }
        p.destroy(); p.waitFor();

        System.out.println("\n⑤ MXBean 호출 비용 (이 JVM, 스레드 약 " + th.getThreadCount() + "개 + 잠자는 스레드 200개 추가)");
        for (int i = 0; i < 200; i++) Thread.ofPlatform().daemon().start(() -> { try { Thread.sleep(60_000); } catch (InterruptedException e) { } });
        bench("MemoryMXBean.getHeapMemoryUsage()", mem::getHeapMemoryUsage);
        bench("MemoryPoolMXBean(전부).getUsage()", () -> ManagementFactory.getMemoryPoolMXBeans().forEach(MemoryPoolMXBean::getUsage));
        bench("GarbageCollectorMXBean(전부).getCollectionCount()", () -> ManagementFactory.getGarbageCollectorMXBeans().forEach(GarbageCollectorMXBean::getCollectionCount));
        bench("OperatingSystemMXBean.getProcessCpuLoad()", os::getProcessCpuLoad);
        bench("ThreadMXBean.getThreadCount()", th::getThreadCount);
        bench("ThreadMXBean.getThreadCpuTime(전부)", () -> { for (long id : th.getAllThreadIds()) th.getThreadCpuTime(id); });
        bench("ThreadMXBean.getThreadInfo(전부, 깊이 0)", () -> th.getThreadInfo(th.getAllThreadIds(), 0));
        bench("ThreadMXBean.dumpAllThreads(false,false)", () -> th.dumpAllThreads(false, false));
        bench("ThreadMXBean.dumpAllThreads(true,true)", () -> th.dumpAllThreads(true, true));
        bench("ThreadMXBean.findDeadlockedThreads()", th::findDeadlockedThreads);

        System.out.println("\n⑥ Prometheus 형식으로 내보내기 — JDK의 HTTP 서버로 /metrics를 만들고 긁어 오기");
        HttpServer hs = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        hs.createContext("/metrics", ex -> {
            byte[] body = prometheus().getBytes();
            ex.getResponseHeaders().add("Content-Type", "text/plain; version=0.0.4");
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(body); }
        });
        hs.start();
        HttpClient hc = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
        String body = hc.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + hs.getAddress().getPort() + "/metrics")).build(), HttpResponse.BodyHandlers.ofString()).body();
        System.out.printf("   GET /metrics → %d줄, %,d B%n", body.lines().count(), body.length());
        body.lines().forEach(x -> System.out.println("     " + x));
        hs.stop(0);
    }

    static void bench(String label, Runnable r) {
        for (int i = 0; i < 200; i++) r.run();
        int n = 0; long t = System.nanoTime(), end = t + 300_000_000L;
        while (System.nanoTime() < end) { r.run(); n++; }
        double us = (System.nanoTime() - t) / 1e3 / n;
        System.out.printf("   %-50s %10.2f µs/번%n", label, us);
    }

    static String prometheus() {
        StringBuilder sb = new StringBuilder();
        sb.append("# HELP jvm_memory_used_bytes 메모리 영역별 사용량\n# TYPE jvm_memory_used_bytes gauge\n");
        for (MemoryPoolMXBean mp : ManagementFactory.getMemoryPoolMXBeans())
            sb.append(String.format("jvm_memory_used_bytes{area=\"%s\",id=\"%s\"} %d%n", mp.getType() == MemoryType.HEAP ? "heap" : "nonheap", mp.getName(), mp.getUsage().getUsed()));
        sb.append("# HELP jvm_gc_collections_total GC 횟수\n# TYPE jvm_gc_collections_total counter\n");
        for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans())
            sb.append(String.format("jvm_gc_collections_total{gc=\"%s\"} %d%n", g.getName(), g.getCollectionCount()));
        sb.append("# HELP jvm_gc_collection_seconds_total GC 누적 시간\n# TYPE jvm_gc_collection_seconds_total counter\n");
        for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans())
            sb.append(String.format(Locale.ROOT, "jvm_gc_collection_seconds_total{gc=\"%s\"} %.3f%n", g.getName(), g.getCollectionTime() / 1000.0));
        ThreadMXBean th = ManagementFactory.getThreadMXBean();
        sb.append("# TYPE jvm_threads_live gauge\njvm_threads_live " + th.getThreadCount() + "\n");
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        sb.append(String.format(Locale.ROOT, "# TYPE process_cpu_usage gauge%nprocess_cpu_usage %.4f%n", Math.max(0, os.getProcessCpuLoad())));
        return sb.toString();
    }
}
