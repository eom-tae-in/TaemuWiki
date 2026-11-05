import java.io.*;
import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.management.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 18-11 장애 사례 연구 — 사례 여섯 개를 작게 재현해 "그때 보였을 증거"를 남겨요.
 *   ① ThreadLocal이 다른 사용자의 정보를 넘겨줌  ② 커넥션 풀 누수  ③ 메타스페이스 OOM(숨은 클래스를 계속 만듦)
 *   ④ 다이렉트 메모리 OOM  ⑤ G1 거대 객체(humongous)  ⑥ 요청마다 만든 스레드 풀(스레드 누수)
 *   javac -d out CaseLab.java && java -Dstdout.encoding=UTF-8 -cp out CaseLab
 */
public class CaseLab {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static volatile Object sink;

    // ① ThreadLocal
    static final ThreadLocal<String> USER = new ThreadLocal<>();
    static String handle(String token) {
        if (token != null) USER.set(token.substring(6));                  // "token-kim" → kim (로그인한 요청만 설정, 지우지 않음)
        return "응답(" + (USER.get() == null ? "손님" : USER.get() + "님") + ")";
    }
    static void threadLocal() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        String[] reqs = { "token-kim", null, "token-lee", null, null };
        StringBuilder sb = new StringBuilder();
        for (String r : reqs) sb.append(r == null ? "익명" : r).append("→").append(pool.submit(() -> handle(r)).get()).append("  ");
        System.out.println("   " + sb);
        pool.shutdown();
    }

    // ② 커넥션 풀 누수
    static final Semaphore POOL = new Semaphore(5);
    static void query(int i) throws Exception {
        if (!POOL.tryAcquire(200, TimeUnit.MILLISECONDS)) throw new IllegalStateException("커넥션을 200 ms 안에 못 얻음");
        if (i % 10 == 3) throw new IOException("쿼리 실패");                // 실패하면 반납 안 함 (finally 없음)
        POOL.release();
    }
    static void poolLeak() throws Exception {
        int ok = 0, failed = 0, timeout = 0; String firstTimeout = null;
        for (int i = 0; i < 80; i++) {
            try { query(i); ok++; }
            catch (IOException e) { failed++; }
            catch (IllegalStateException e) { timeout++; if (firstTimeout == null) firstTimeout = "요청 #" + i + " (남은 커넥션 " + POOL.availablePermits() + ")"; }
        }
        System.out.printf("   요청 80건: 성공 %d · 쿼리 실패 %d · 커넥션 대기 시간 초과 %d · 처음 시간 초과 %s%n", ok, failed, timeout, firstTimeout);
    }

    // ③ 메타스페이스: 요청마다 새 숨은 클래스를 만들고 캐시에 붙잡음
    static void metaspace() throws Throwable {
        List<Class<?>> cache = new ArrayList<>();
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        long t = System.nanoTime();
        var ms = ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getName().equals("Metaspace")).findFirst().orElseThrow();
        try {
            for (int i = 0; ; i++) {
                byte[] bytes = ClassFile.of().build(ClassDesc.of("CaseLab$Gen"), cb -> cb.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL)
                        .withMethod("id", MethodTypeDesc.of(ConstantDescs.CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, mb -> mb.withCode(c -> c.ldc(42).ireturn())));
                cache.add(lookup.defineHiddenClass(bytes, true).lookupClass());
                if (i % 20000 == 0) System.out.printf("   %,7d개 · 메타스페이스 %,d KB · 로드된 클래스 %,d%n", i, ms.getUsage().getUsed() >> 10, ManagementFactory.getClassLoadingMXBean().getLoadedClassCount());
            }
        } catch (OutOfMemoryError e) {
            int n = cache.size(); cache.clear();
            System.out.printf("   %,d개째에서 %s: %s (%.1f초)%n", n, e.getClass().getSimpleName(), e.getMessage(), (System.nanoTime() - t) / 1e9);
        }
    }

    // ④ 다이렉트 메모리
    static void direct() {
        List<ByteBuffer> kept = new ArrayList<>();
        try { while (true) kept.add(ByteBuffer.allocateDirect(1 << 20)); }
        catch (OutOfMemoryError e) {
            int n = kept.size();
            var bp = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream().filter(b -> b.getName().equals("direct")).findFirst().orElseThrow();
            System.out.printf("   1 MiB 버퍼 %d개째에서 %s: %s%n   BufferPoolMXBean direct: %d개 · %,d B · 힙 사용 %,d KB%n", n, e.getClass().getSimpleName(), e.getMessage(),
                    bp.getCount(), bp.getMemoryUsed(), ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 10);
        }
    }

    // ⑤ 거대 객체: 영역(1 MiB)의 절반 이상인 배열
    static void humongous(int kb) {
        long end = System.nanoTime() + 3_000_000_000L, n = 0;
        while (System.nanoTime() < end) { sink = new byte[kb * 1024]; n++; }
        System.out.println("ALLOCS " + n);
    }

    // ⑥ 스레드 누수: 요청마다 새 풀
    static void threadLeak() throws Exception {
        ThreadMXBean th = ManagementFactory.getThreadMXBean();
        int before = th.getThreadCount();
        for (int i = 1; i <= 300; i++) {
            ExecutorService perRequest = Executors.newFixedThreadPool(2);       // shutdown() 없음
            perRequest.submit(() -> sink = "x").get();
            perRequest.submit(() -> sink = "y").get();
            if (i % 100 == 0) System.out.printf("   요청 %d건 뒤 스레드 %d개 (처음 %d) · 그중 'pool-' 스레드 %d개%n", i, th.getThreadCount(), before,
                    Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().startsWith("pool-")).count());
        }
        long rss = Files.readAllLines(Path.of("/proc/self/status")).stream().filter(l -> l.startsWith("VmRSS")).mapToLong(l -> Long.parseLong(l.replaceAll("\\D", ""))).findFirst().orElse(0);
        System.out.printf("   프로세스 RSS %,d KB · 스레드 하나의 기본 스택 예약 %s%n", rss, ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).getVMOption("ThreadStackSize").getValue() + " KB");
        System.out.println("   main이 끝나도 닫지 않은 풀의 (데몬이 아닌) 스레드 600개가 JVM 종료를 막아요 → 여기선 System.exit로 끝냄");
        System.exit(0);
    }

    static List<String> run(String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA)); c.addAll(List.of(args));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) {
            switch (a[0]) {
                case "metaspace" -> metaspace();
                case "direct" -> direct();
                case "humongous" -> humongous(Integer.parseInt(a[1]));
                case "threads" -> threadLeak();
            }
            return;
        }
        String cp = System.getProperty("java.class.path");
        System.out.println("① ThreadLocal을 지우지 않은 스레드 풀 — 익명 요청이 앞 사람의 이름으로 응답받음");
        threadLocal();
        System.out.println("\n② 실패할 때 반납하지 않는 커넥션 풀(크기 5, 10건 중 1건 실패)");
        poolLeak();
        System.out.println("\n③ 요청마다 새 클래스를 만들어 캐시에 붙잡기 (-XX:MaxMetaspaceSize=32m)");
        run("-XX:MaxMetaspaceSize=32m", "-Dstdout.encoding=UTF-8", "-cp", cp, "CaseLab", "metaspace").forEach(System.out::println);
        System.out.println("\n④ 다이렉트 버퍼를 붙잡기 (-XX:MaxDirectMemorySize=32m, -Xmx256m)");
        run("-XX:MaxDirectMemorySize=32m", "-Xmx256m", "-Dstdout.encoding=UTF-8", "-cp", cp, "CaseLab", "direct").forEach(System.out::println);
        System.out.println("\n⑤ G1 거대 객체 — 영역 1 MiB에서 400 KB 배열 vs 600 KB 배열을 3초 동안 (-Xmx256m)");
        for (int kb : new int[] { 400, 600 }) {
            List<String> out = run("-XX:+UseG1GC", "-XX:G1HeapRegionSize=1m", "-Xmx256m", "-Xlog:gc", "-cp", cp, "CaseLab", "humongous", String.valueOf(kb));
            long allocs = out.stream().filter(l -> l.startsWith("ALLOCS")).mapToLong(l -> Long.parseLong(l.split(" ")[1])).findFirst().orElse(0);
            Map<String, Long> causes = new TreeMap<>();
            String sample = null;
            for (String l : out) {
                if (!l.contains("Pause")) continue;
                var m = java.util.regex.Pattern.compile("Pause \\w+(?: \\(([^)]+)\\))? \\(([^)]+)\\) \\d").matcher(l);
                String last = m.find() ? (m.group(1) == null ? m.group(2) : m.group(1) + " / " + m.group(2)) : null;
                if (last != null) { causes.merge(last, 1L, Long::sum); if (sample == null) sample = l.replaceAll("^\\[[^]]+\\]\\[[^]]+\\]\\[[^]]+\\] *", ""); }
            }
            System.out.printf("   %d KB 배열 %,d개 할당 · GC 원인별 %s%n      예: %s%n", kb, allocs, causes, sample);
        }
        System.out.println("\n⑥ 요청마다 Executors.newFixedThreadPool(2)를 만들고 닫지 않기");
        run("-Dstdout.encoding=UTF-8", "-cp", cp, "CaseLab", "threads").forEach(System.out::println);
    }
}
