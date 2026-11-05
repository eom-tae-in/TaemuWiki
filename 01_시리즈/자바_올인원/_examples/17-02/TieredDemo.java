import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import javax.management.*;

/**
 * 17-02 계층형 컴파일 — 0~4단계, 몇 번 불려야 올라가나(-Xbatch로 정확히), 단순 메서드의 1단계,
 * 단계별 속도(3단계의 프로파일 비용), 컴파일러 스레드 수, 컴파일에 든 시간(CITime), 코드 캐시의 세 구역과 가득 찼을 때.
 *   javac -d out TieredDemo.java && java -Dstdout.encoding=UTF-8 -cp out TieredDemo
 */
public class TieredDemo {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static void show(String title, List<String> lines) { System.out.println(title); lines.forEach(l -> System.out.println("   " + l)); }
    static volatile long sink;

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a); return; }
        when();
        levels();
        compilerThreads();
        citime();
        codeCache();
    }

    static void child(String[] a) throws Throwable {
        switch (a[0]) {
            case "when" -> whenChild();
            case "speed" -> speedChild();
            case "busy" -> busyChild();
            case "segments" -> segments();
            case "fill" -> fillChild(Integer.parseInt(a[1]));
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // ---------- ① 몇 번 불려야 올라가나 ----------
    static final class Box { int value = 7; int getValue() { return value; } }   // 필드 하나 돌려주는 단순 메서드(접근자)
    static final Box BOX = new Box();
    static long work(int n) { long s = 0; for (int i = 0; i < n; i++) s += i * 31L ^ n; return s; }

    static void whenChild() {
        for (int call = 1; call <= 12_000; call++) {
            sink += work(10);                                    // 반복문 10번짜리
            sink += BOX.getValue();
            System.out.println("CALL " + call);
        }
    }
    static void when() throws Exception {
        System.out.println("① 몇 번 불려야 몇 단계로 가나 (-Xbatch: 컴파일이 끝날 때까지 호출한 스레드가 기다려 순서가 정확해짐)");
        List<String> out = run("-Xbatch", "-XX:+PrintCompilation", "TieredDemo", "when");
        int lastCall = 0;
        for (String l : out) {
            if (l.startsWith("CALL ")) { lastCall = Integer.parseInt(l.substring(5)); continue; }
            if (l.contains("TieredDemo::work") || l.contains("Box::getValue") || l.contains("TieredDemo::whenChild")) {
                String[] p = l.trim().split("\\s+");
                System.out.printf("   %-58s ← %,d번째 호출 때%n", l.trim().replaceAll("\\s+", " ").replaceAll("^\\d+ \\d+ ", ""), lastCall + 1);
            }
        }
    }

    // ---------- ② 단계별 속도 ----------
    static long loop(int[] arr) { long s = 0; for (int v : arr) { if (v % 3 == 0) s += v; else s -= v >> 1; } return s; }
    static void speedChild() {
        int[] arr = new int[100_000];
        for (int i = 0; i < arr.length; i++) arr[i] = i * 7 % 1000;
        for (int i = 0; i < 2000; i++) sink += loop(arr);           // 데우기
        long s = System.nanoTime();
        for (int i = 0; i < 2000; i++) sink += loop(arr);
        System.out.printf("RESULT %.1f%n", (System.nanoTime() - s) / 2000.0 / 1000.0);
    }
    static void levels() throws Exception {
        System.out.println("② 같은 메서드를 각 단계에서만 돌리면 (배열 10만 칸 훑기 한 번, µs)");
        String[][] cfg = { { "0단계 인터프리터", "-Xint" }, { "1단계 C1 (프로파일 없음)", "-XX:TieredStopAtLevel=1" }, { "2단계 C1 + 호출·반복 횟수만", "-XX:TieredStopAtLevel=2" },
                { "3단계 C1 + 전체 프로파일", "-XX:TieredStopAtLevel=3" }, { "4단계 C2 (기본 경로)", "-XX:TieredStopAtLevel=4" } };
        for (String[] c : cfg) {
            String r = run(c[1], "TieredDemo", "speed").stream().filter(l -> l.startsWith("RESULT")).findFirst().orElse("RESULT ?").substring(7);
            System.out.printf("   %-26s %8s µs%n", c[0], r);
        }
        // C2가 바쁘면 2단계로
        List<String> out = run("-XX:+PrintCompilation", "-XX:CICompilerCount=2", "TieredDemo", "busy");
        long l2 = out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+[ %sbn!]*2\\s+.*")).count();
        long l3 = out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+[ %sbn!]*3\\s+.*")).count();
        long l4 = out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+[ %sbn!]*4\\s+.*")).count();
        long l1 = out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+[ %sbn!]*1\\s+.*")).count();
        System.out.printf("   메서드 600개를 한꺼번에 뜨겁게 했을 때 컴파일 단계별 횟수: 1단계 %d · 2단계 %d · 3단계 %d · 4단계 %d (C2 대기열이 길면 2단계로 우회)%n", l1, l2, l3, l4);
    }
    /** 서로 다른 메서드 600개(생성한 클래스)를 동시에 뜨겁게 만들어 C2 대기열을 채움 */
    static void busyChild() throws Throwable {
        List<MethodHandle> hs = generate(600, 3);
        for (int r = 0; r < 20_000; r++) for (MethodHandle h : hs) sink += (long) h.invokeExact(r);
    }

    // ---------- ③ 컴파일러 스레드 ----------
    static void compilerThreads() throws Exception {
        System.out.println("③ CPU 수에 따른 JIT 컴파일러 스레드 수(CICompilerCount)와 C1:C2 나눔");
        for (int cpu : new int[] { 1, 2, 4, 8, 16, 32, 64 }) {
            List<String> out = run("-XX:ActiveProcessorCount=" + cpu, "-XX:+PrintFlagsFinal", "-version");
            String cc = out.stream().filter(l -> l.matches(".*\\sCICompilerCount\\s+=.*")).map(l -> l.split("=")[1].trim().split("\\s+")[0]).findFirst().orElse("?");
            System.out.printf("   CPU %2d개 → 컴파일러 스레드 %s개%n", cpu, cc);
        }
    }

    // ---------- ④ 컴파일에 든 시간 ----------
    static void citime() throws Exception {
        System.out.println("④ -XX:+CITime — 컬렉션·스트림·정규식을 1초 남짓 쓰는 부하의 컴파일 통계");
        List<String> out = run("-XX:+CITime", "TieredDemo", "segments");
        for (String l : out) {
            String t = l.trim();
            if (t.startsWith("C1 {") || t.startsWith("C2 {") || t.startsWith("Accumulated compiler times") || t.startsWith("Total compilation time")
                    || t.startsWith("Total compiled methods") || t.startsWith("Total compiled bytecodes") || t.startsWith("nmethod code size"))
                System.out.println("   " + t.replaceAll("\\s+", " "));
        }
    }

    // ---------- ⑤ 코드 캐시 ----------
    static void segments() throws Exception {
        // 평범한 부하: 컬렉션·스트림·정규식
        long end = System.nanoTime() + 1_200_000_000L;
        Pattern p = Pattern.compile("(\\w+)@(\\w+)\\.com");
        while (System.nanoTime() < end) {
            List<String> l = IntStream.range(0, 2000).mapToObj(i -> "user" + i + "@site" + (i % 13) + ".com").collect(Collectors.toList());
            Map<String, Long> m = l.stream().map(p::matcher).filter(Matcher::matches).collect(Collectors.groupingBy(mt -> mt.group(2), TreeMap::new, Collectors.counting()));
            Collections.shuffle(l, new Random(1));
            Collections.sort(l);
            sink += m.size() + l.get(0).length();
        }
        String cc = (String) ManagementFactory.getPlatformMBeanServer().invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"), "compilerCodecache", new Object[] { null },
                new String[] { String[].class.getName() });
        cc.lines().filter(x -> x.startsWith("CodeHeap") || x.trim().startsWith("total_blobs")).forEach(x -> System.out.println("CODECACHE " + x.trim()));
    }
    static void codeCache() throws Exception {
        System.out.println("⑤ 코드 캐시의 세 구역 — 같은 부하가 끝났을 때(jcmd Compiler.codecache와 같은 내용)");
        run("TieredDemo", "segments").stream().filter(l -> l.startsWith("CODECACHE")).forEach(l -> System.out.println("   " + l.substring(10).replaceAll("\\s+", " ")));
        System.out.println("   서로 다른 뜨거운 메서드(반복문 300번) 2,000개를 만들어 300번씩 네 차례 호출 — 코드 캐시 크기만 바꿔서");
        String[][] cfg = { { "기본(240m)" }, { "3m", "-XX:ReservedCodeCacheSize=3m" }, { "3m, 비우기 끔", "-XX:ReservedCodeCacheSize=3m", "-XX:-UseCodeCacheFlushing" } };
        for (String[] c : cfg) {
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length));
            args.addAll(List.of("TieredDemo", "fill", "2000"));
            List<String> out = run(args.toArray(String[]::new));
            out.stream().filter(l -> l.startsWith("RESULT") || l.contains("[warning][codecache] CodeCache is full")).forEach(l -> System.out.printf("   %-14s %s%n", c[0],
                    l.startsWith("RESULT") ? l.substring(7) : l.replaceAll("^\\[[^]]*\\]", "").trim()));
        }
    }
    static void fillChild(int n) throws Throwable {
        List<java.util.function.LongUnaryOperator> ops = generateOps(n, 300);
        double[] t = new double[4];
        for (int phase = 0; phase < 4; phase++) {
            long s = System.nanoTime();
            for (int r = 0; r < 300; r++) for (var op : ops) sink += op.applyAsLong(r);
            t[phase] = (System.nanoTime() - s) / 1e6;
        }
        CompilationMXBean c = ManagementFactory.getCompilationMXBean();
        long used = ManagementFactory.getMemoryPoolMXBeans().stream().filter(m -> m.getType() == MemoryType.NON_HEAP && (m.getName().startsWith("CodeHeap") || m.getName().equals("CodeCache")))
                .mapToLong(m -> m.getUsage().getUsed()).sum();
        System.out.printf("RESULT %,d개 × 300번 호출을 네 번: %.0f · %.0f · %.0f · %.0f ms · 코드 캐시 사용 %.1f MiB · 누적 컴파일 시간 %,d ms%n", n, t[0], t[1], t[2], t[3], used / 1048576.0,
                c.getTotalCompilationTime());
    }
    /** LongUnaryOperator를 구현한 서로 다른 클래스 n개 */
    static List<java.util.function.LongUnaryOperator> generateOps(int n, int body) throws Throwable {
        List<java.util.function.LongUnaryOperator> out = new ArrayList<>();
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        ClassDesc iface = ClassDesc.of("java.util.function.LongUnaryOperator");
        for (int k = 0; k < n; k++) {
            final int kk = k;
            byte[] bytes = ClassFile.of().build(ClassDesc.of("Op" + k), cb -> cb.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL).withSuperclass(ConstantDescs.CD_Object)
                    .withInterfaceSymbols(iface)
                    .withMethodBody(ConstantDescs.INIT_NAME, ConstantDescs.MTD_void, ClassFile.ACC_PUBLIC,
                            code -> code.aload(0).invokespecial(ConstantDescs.CD_Object, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void).return_())
                    .withMethodBody("applyAsLong", MethodTypeDesc.of(ConstantDescs.CD_long, ConstantDescs.CD_long), ClassFile.ACC_PUBLIC, code -> {
                        // for (int i = 0; i < body; i++) x = (x ^ K) * 3 + i;   (K는 클래스마다 다름)
                        java.lang.classfile.Label loop = code.newLabel(), end = code.newLabel();
                        code.iconst_0().istore(3).labelBinding(loop).iload(3).loadConstant(body).if_icmpge(end)
                                .lload(1).loadConstant((long) (kk * 31 + 7)).lxor().loadConstant(3L).lmul().iload(3).i2l().ladd().lstore(1)
                                .iinc(3, 1).goto_(loop).labelBinding(end).lload(1).lreturn();
                    }));
            MethodHandles.Lookup hl = lookup.defineHiddenClass(bytes, true);
            out.add((java.util.function.LongUnaryOperator) hl.findConstructor(hl.lookupClass(), MethodType.methodType(void.class)).invoke());
        }
        return out;
    }

    /** 서로 다른 정적 메서드 long mK(int) 를 가진 클래스를 n개 만들어 핸들로 돌려줌. body는 반복 연산 개수 */
    static List<MethodHandle> generate(int n, int body) throws Exception {
        List<MethodHandle> hs = new ArrayList<>();
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        for (int k = 0; k < n; k++) {
            final int kk = k;
            String name = "Gen" + k;
            byte[] bytes = ClassFile.of().build(ClassDesc.of(name), cb -> cb.withFlags(ClassFile.ACC_PUBLIC).withSuperclass(ConstantDescs.CD_Object)
                    .withMethodBody("m", MethodTypeDesc.of(ConstantDescs.CD_long, ConstantDescs.CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> {
                        code.iload(0).i2l();
                        for (int j = 0; j < body; j++) { code.loadConstant((long) (kk * 31 + j)); code.lxor(); code.loadConstant(3L); code.lmul(); }
                        code.lreturn();
                    }));
            MethodHandles.Lookup hl = lookup.defineHiddenClass(bytes, true);
            hs.add(hl.findStatic(hl.lookupClass(), "m", MethodType.methodType(long.class, int.class)));
        }
        return hs;
    }
}
