import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 15-01 JVM 아키텍처 한 장 정리 — 돌고 있는 JVM 안을 부품별로 들여다보기.
 *   javac -d out ArchDemo.java && java -Dstdout.encoding=UTF-8 -cp out ArchDemo
 *   (스스로 -XX:NativeMemoryTracking=summary를 준 새 JVM을 띄워 그 안에서 조사해요)
 */
public class ArchDemo {
    public static void main(String[] a) throws Exception {
        if (a.length == 0) {
            String jbin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            Process p = new ProcessBuilder(jbin, "-XX:NativeMemoryTracking=summary", "-Dstdout.encoding=UTF-8",
                    "-cp", System.getProperty("java.class.path"), "ArchDemo", "child").redirectErrorStream(true).start();
            new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).forEach(System.out::println);
            System.exit(p.waitFor());
        }
        identity();
        loaders();
        execution();
        memory();
        String pid = String.valueOf(ProcessHandle.current().pid());
        threads(pid);
        nmt(pid);
    }

    static void identity() throws Exception {
        System.out.println("① 이 JVM은 누구인가 — 명세와 구현");
        for (String k : new String[] { "java.vm.specification.name", "java.vm.specification.version", "java.vm.name", "java.vm.vendor", "java.vm.version", "java.vm.info" })
            System.out.printf("   %-30s = %s%n", k, System.getProperty(k));
        byte[] cls = ArchDemo.class.getResourceAsStream("ArchDemo.class").readAllBytes();
        System.out.printf("   ArchDemo.class 첫 8바이트: %02X %02X %02X %02X | 부 버전 %d · 주 버전 %d%n",
                cls[0], cls[1], cls[2], cls[3], ((cls[4] & 0xFF) << 8) | (cls[5] & 0xFF), ((cls[6] & 0xFF) << 8) | (cls[7] & 0xFF));
    }

    static void loaders() {
        System.out.println("② 클래스 로더 서브시스템 — 로더 사슬과 불러온 클래스 수");
        ClassLoader cl = ArchDemo.class.getClassLoader();
        StringBuilder sb = new StringBuilder("   ArchDemo → ");
        while (cl != null) { sb.append(cl.getName()).append("(").append(cl.getClass().getSimpleName()).append(") → "); cl = cl.getParent(); }
        sb.append("null(부트스트랩, JVM 안의 C++ 코드)");
        System.out.println(sb);
        System.out.println("   String의 로더: " + String.class.getClassLoader() + " · java.sql.Driver의 로더: " + loaderName("java.sql.Driver"));
        ClassLoadingMXBean c = ManagementFactory.getClassLoadingMXBean();
        System.out.printf("   지금까지 불러온 클래스 %,d개 (현재 %,d개 · 내린 것 %d개)%n", c.getTotalLoadedClassCount(), c.getLoadedClassCount(), c.getUnloadedClassCount());
    }
    static String loaderName(String cn) { try { ClassLoader l = Class.forName(cn).getClassLoader(); return l == null ? "null" : l.getName(); } catch (Exception e) { return e.toString(); } }

    static void execution() {
        System.out.println("③ 실행 엔진 — JIT 컴파일러와 GC");
        CompilationMXBean comp = ManagementFactory.getCompilationMXBean();
        System.out.println("   JIT: " + comp.getName() + " · 지금까지 컴파일에 쓴 시간 " + comp.getTotalCompilationTime() + " ms");
        for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans())
            System.out.println("   GC: " + g.getName() + " (맡은 영역 " + String.join(", ", g.getMemoryPoolNames()) + ")");
    }

    static void memory() {
        System.out.println("④ 런타임 데이터 영역 — 메모리 풀 (committed)");
        for (MemoryPoolMXBean m : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage u = m.getUsage();
            System.out.printf("   %-6s %-34s 사용 %,8d KiB · 확보 %,8d KiB%n", m.getType() == MemoryType.HEAP ? "[힙]" : "[힙밖]", m.getName(), u.getUsed() / 1024, u.getCommitted() / 1024);
        }
    }

    static String jcmd(String pid, String... cmd) throws Exception {
        String jcmd = Path.of(System.getProperty("java.home"), "bin", "jcmd").toString();
        List<String> args = new ArrayList<>(List.of(jcmd, pid)); args.addAll(List.of(cmd));
        Process p = new ProcessBuilder(args).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        p.waitFor();
        return out;
    }

    static void threads(String pid) throws Exception {
        System.out.println("⑤ 이 JVM 안에서 돌고 있는 스레드 (jcmd Thread.print) — 내 코드는 main 하나뿐인데");
        String dump = jcmd(pid, "Thread.print");
        Matcher m = Pattern.compile("^\"([^\"]+)\"(.*)$", Pattern.MULTILINE).matcher(dump);
        // 덤프에서 JavaThread는 "이름" #번호 형식, 자바 코드를 돌리지 않는 JVM 내부 스레드는 번호 없이 os_prio부터
        List<String> javaThreads = new ArrayList<>(), vm = new ArrayList<>();
        while (m.find()) (m.group(2).trim().startsWith("#") ? javaThreads : vm).add(m.group(1));
        Set<String> visible = new TreeSet<>();
        for (Thread t : Thread.getAllStackTraces().keySet()) visible.add(t.getName());
        List<String> hidden = new ArrayList<>(javaThreads);
        hidden.removeIf(n -> visible.stream().anyMatch(n::startsWith));      // "process reaper (pid N)"처럼 이름 뒤에 덧붙는 경우
        System.out.println("   자바 코드에서 보이는 스레드 " + visible.size() + "개 (Thread.getAllStackTraces): " + visible);
        System.out.println("     (process reaper는 이 프로그램이 jcmd를 자식 프로세스로 띄워서 생긴 스레드)");
        System.out.println("   JavaThread지만 자바 코드에는 숨긴 스레드 " + hidden.size() + "개: " + hidden);
        System.out.println("   자바 코드를 돌리지 않는 JVM 내부 스레드 " + vm.size() + "개: " + vm);
    }

    static void nmt(String pid) throws Exception {
        System.out.println("⑥ JVM이 운영체제에서 받은 메모리, 부품별 (jcmd VM.native_memory summary, committed)");
        String out = jcmd(pid, "VM.native_memory", "summary", "scale=KB");
        Matcher tot = Pattern.compile("Total: reserved=(\\d+)KB, committed=(\\d+)KB").matcher(out);
        if (tot.find()) System.out.printf("   전체: 예약 %,d KiB · 확보 %,d KiB%n", Long.parseLong(tot.group(1)), Long.parseLong(tot.group(2)));
        Matcher m = Pattern.compile("^-\\s+(.+?) \\(reserved=(\\d+)KB, committed=(\\d+)KB[^)]*\\)", Pattern.MULTILINE).matcher(out);
        List<long[]> rows = new ArrayList<>(); List<String> names = new ArrayList<>();
        while (m.find()) { names.add(m.group(1).trim()); rows.add(new long[] { Long.parseLong(m.group(2)), Long.parseLong(m.group(3)) }); }
        Integer[] idx = new Integer[rows.size()];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        Arrays.sort(idx, (x, y) -> Long.compare(rows.get(y)[1], rows.get(x)[1]));
        for (int i : idx) if (rows.get(i)[1] >= 64) System.out.printf("   %-28s 확보 %,8d KiB  (예약 %,9d KiB)%n", names.get(i), rows.get(i)[1], rows.get(i)[0]);
    }
}
