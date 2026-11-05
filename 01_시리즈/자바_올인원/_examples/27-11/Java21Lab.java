import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;
import javax.crypto.KEM;
import javax.crypto.SecretKey;

/**
 * 27-11 Java 21 — ① javac --release 20·21·22·25(String Templates의 운명 포함), ② 가상 스레드: 만드는 비용과 캐리어 스레드,
 * ③ Sequenced Collections와 List+Deque 충돌, ④ 패턴 매칭의 컴파일 시점 검사, ⑤ 세대별 ZGC(JDK 21 두 모드 vs 25),
 * ⑥ 동적 에이전트 로딩 경고(JEP 451, 자기 자신에게만), ⑦ KEM API. 파일은 work/에만 두고 지워요.
 */
public class Java21Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";
    static final String JAVAC21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/javac";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            virtualThreads();
            sequenced();
            patterns();
            generationalZgc();
            dynamicAgent();
            kem();
        } finally {
            clean();
        }
    }

    // ---------- ① --release ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("Thread.ofVirtual().start(r)", "class A { Object f(Runnable r) { return Thread.ofVirtual().start(r); } }");
        SNIPPETS.put("newVirtualThreadPerTaskExecutor()", "class A { Object f() { return java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor(); } }");
        SNIPPETS.put("list.reversed() · getFirst()", "class A { Object f(java.util.List<Integer> l) { return l.reversed().getFirst(); } }");
        SNIPPETS.put("LinkedHashMap.putFirst", "class A { void f(java.util.LinkedHashMap<String, Integer> m) { m.putFirst(\"a\", 1); } }");
        SNIPPETS.put("case Point(int x, int y) 레코드 패턴", "class A { record P(int x, int y) { } int f(Object o) { return switch (o) { case P(int x, int y) -> x + y; default -> 0; }; } }");
        SNIPPETS.put("case Integer i when i > 0", "class A { int f(Object o) { return switch (o) { case Integer i when i > 0 -> i; case null -> -1; default -> 0; }; } }");
        SNIPPETS.put("Math.clamp · sb.repeat", "class A { Object f() { return Math.clamp(15, 0, 10) + new StringBuilder().repeat(\"ab\", 2).toString(); } }");
        SNIPPETS.put("try (HttpClient c = …)", "class A { void f() { try (var c = java.net.http.HttpClient.newHttpClient()) { } } }");
        SNIPPETS.put("javax.crypto.KEM", "class A { Object f() throws Exception { return javax.crypto.KEM.getInstance(\"DHKEM\"); } }");
        SNIPPETS.put("class X implements List, Deque", "abstract class A<E> implements java.util.List<E>, java.util.Deque<E> { }");
        SNIPPETS.put("int _ = 1; (21 미리보기 → 22)", "class A { void f() { int _ = 1; } }");
        SNIPPETS.put("STR.\"hi \\{n}\" (21 미리보기 → 철회)", "class A { String f() { String n = \"x\"; return STR.\"hi \\{n}\"; } }");
    }

    static int seq;

    static String javac(String src, String rel) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err),
                "--release", rel, "-Xlint:-options", "-d", dir.toString(), dir.resolve("A.java").toString());
        return rc == 0 ? "O" : "X";
    }

    static void probe() throws Exception {
        System.out.println("① javac --release 20 · 21 · 22 · 25 (JDK 25의 javac)");
        System.out.printf("  %-40s %s%n", "", "20 21 22 25");
        for (var e : SNIPPETS.entrySet()) {
            StringBuilder row = new StringBuilder();
            for (String rel : List.of("20", "21", "22", "25")) row.append(javac(e.getValue(), rel)).append("  ");
            System.out.printf("  %-40s %s%n", e.getKey(), row.toString().strip());
        }
        Path st = W.resolve("st");
        Files.createDirectories(st);
        Files.writeString(st.resolve("S.java"), "public class S { public static void main(String[] a) { String n = \"kim\"; System.out.print(STR.\"hi \\{n}\"); } }");
        if (Files.exists(Path.of(JAVAC21))) {
            Out c = run(JAVAC21, "--release", "21", "--enable-preview", "-d", st.toString(), st.resolve("S.java").toString());
            Out r = run(J21, "--enable-preview", "-cp", st.toString(), "S");
            System.out.println("  String Templates · JDK 21 javac --enable-preview → " + c.text().lines().findFirst().orElse("(메시지 없음)") + " | JDK 21 실행 → " + r.text());
            Out r25 = run(JAVA, "--enable-preview", "-cp", st.toString(), "S");
            System.out.println("  그 클래스 파일(21 미리보기)을 JDK 25에서 --enable-preview로 실행 → " + r25.text().lines().skip(1).findFirst().orElse("").strip());
        }
        StringWriter err = new StringWriter();
        ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), "--release", "25", "--enable-preview", "-d", st.toString(), st.resolve("S.java").toString());
        System.out.println("  String Templates · JDK 25 javac --enable-preview → " + err.toString().lines().findFirst().orElse("").replace(st.resolve("S.java").toString(), "S.java"));
        System.out.println();
    }

    record Out(String text, int rc) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Out(out.strip(), p.waitFor());
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-nowarn", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? "" : err.toString().lines().filter(l -> l.contains("error")).findFirst().orElse("오류");
    }

    // ---------- ② 가상 스레드 ----------

    static void virtualThreads() throws Exception {
        System.out.println("② 가상 스레드(19·20 미리보기 → 21 정식, JEP 444) — 모두 latch에서 기다리게 해 두고 만들기");
        for (int round = 0; round < 3; round++) {
            int platform = 2_000, virtual = 100_000;
            CountDownLatch gate = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>(platform);
            long t = System.nanoTime();
            for (int i = 0; i < platform; i++) ts.add(Thread.ofPlatform().start(() -> await(gate)));
            long pNs = System.nanoTime() - t;
            int osThreads = java.lang.management.ManagementFactory.getThreadMXBean().getThreadCount();
            gate.countDown();
            for (Thread th : ts) th.join();

            CountDownLatch gate2 = new CountDownLatch(1);
            Set<String> carriers = ConcurrentHashMap.newKeySet();
            List<Thread> vs = new ArrayList<>(virtual);
            t = System.nanoTime();
            for (int i = 0; i < virtual; i++) vs.add(Thread.ofVirtual().start(() -> {
                String s = Thread.currentThread().toString();
                carriers.add(s.substring(s.indexOf('@') + 1));
                await(gate2);
            }));
            long vNs = System.nanoTime() - t;
            int osThreads2 = java.lang.management.ManagementFactory.getThreadMXBean().getThreadCount();
            gate2.countDown();
            for (Thread th : vs) th.join();
            System.out.printf("  %d회: 플랫폼 스레드 %d개 %.1fms(개당 %.1fµs, 이때 OS 스레드 %d개) | 가상 스레드 %d개 %.1fms(개당 %.2fµs, 이때 OS 스레드 %d개, 캐리어 %s)%n",
                    round + 1, platform, pNs / 1e6, pNs / 1e3 / platform, osThreads, virtual, vNs / 1e6, vNs / 1e3 / virtual, osThreads2, carriers.stream().sorted().toList());
        }
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            var f = ex.submit(() -> Thread.currentThread().isVirtual() + " daemon=" + Thread.currentThread().isDaemon() + " group=" + Thread.currentThread().getThreadGroup().getName());
            System.out.println("  가상 스레드의 성질: isVirtual=" + f.get());
        }
        System.out.println();
    }

    static void await(CountDownLatch l) {
        try { l.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ---------- ③ Sequenced Collections ----------

    static void sequenced() throws Exception {
        System.out.println("③ Sequenced Collections(21, JEP 431) — '순서 있는 컬렉션'에 공통 이름을");
        List<Integer> list = new ArrayList<>(List.of(1, 2, 3));
        List<Integer> rev = list.reversed();
        rev.add(0);
        System.out.println("  List.reversed()는 뷰: 뷰에 add(0) → 원본 " + list + ", 뷰 " + rev + ", getFirst/getLast " + list.getFirst() + "/" + list.getLast());
        LinkedHashSet<String> set = new LinkedHashSet<>(List.of("a", "b", "c"));
        set.addFirst("c");
        set.addLast("a");
        System.out.println("  LinkedHashSet addFirst(\"c\")·addLast(\"a\") → " + set + " (이미 있으면 자리를 옮겨요), reversed " + set.reversed());
        LinkedHashMap<String, Integer> map = new LinkedHashMap<>();
        map.put("x", 1);
        map.put("y", 2);
        map.putFirst("y", 3);
        System.out.println("  LinkedHashMap putFirst(\"y\", 3) → " + map + ", firstEntry " + map.firstEntry() + ", sequencedKeySet().reversed() " + map.sequencedKeySet().reversed());
        String um;
        try { Collections.unmodifiableSequencedCollection(list).reversed().add(9); um = "추가됨"; } catch (UnsupportedOperationException e) { um = "UOE"; }
        String emptyFirst;
        try { new ArrayList<Integer>().getFirst(); emptyFirst = "?"; } catch (java.util.NoSuchElementException e) { emptyFirst = "NoSuchElementException"; }
        System.out.println("  불변 뷰의 reversed()에 add → " + um + " | 빈 리스트 getFirst() → " + emptyFirst + " (get(0)은 IndexOutOfBounds)");
        Path d = W.resolve("ld");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Both.java"), "abstract class Both<E> implements java.util.List<E>, java.util.Deque<E> { }");
        System.out.println("  List와 Deque를 함께 구현한 클래스 · --release 20 → " + (compile(d.resolve("o20"), "--release", "20", d.resolve("Both.java").toString()).isEmpty() ? "컴파일 성공" : "실패")
                + " | --release 21 → " + compile(d.resolve("o21"), "--release", "21", d.resolve("Both.java").toString()).replace(d.resolve("Both.java").toString(), "Both.java"));
        System.out.println();
    }

    // ---------- ④ 패턴 매칭 ----------

    static void patterns() throws Exception {
        System.out.println("④ 레코드 패턴·switch 패턴(21, JEP 440·441) — 컴파일러가 잡아 주는 것");
        Path d = W.resolve("pat");
        Files.createDirectories(d);
        String base = "sealed interface Shape permits Circle, Square { } record Circle(double r) implements Shape { } record Square(double s) implements Shape { } ";
        Map<String, String> cases = new LinkedHashMap<>();
        cases.put("sealed 전부 다룸(default 없음)", base + "class A { double f(Shape s) { return switch (s) { case Circle c -> c.r(); case Square q -> q.s(); }; } }");
        cases.put("Square를 빠뜨림", base + "class A { double f(Shape s) { return switch (s) { case Circle c -> c.r(); }; } }");
        cases.put("넓은 case가 좁은 case 앞에", "class A { int f(Object o) { return switch (o) { case CharSequence c -> 1; case String s -> 2; default -> 0; }; } }");
        cases.put("가드 있는 case만으로 끝냄", "class A { int f(Integer i) { return switch (i) { case Integer x when x > 0 -> 1; }; } }");
        cases.put("case null 없이 null 넣기(실행)", "public class A { static int f(Object o) { return switch (o) { case String s -> 1; default -> 0; }; } public static void main(String[] a) { try { f(null); System.out.print(\"통과\"); } catch (NullPointerException e) { System.out.print(\"NullPointerException\"); } } }");
        int k = 0;
        for (var e : cases.entrySet()) {
            Path dir = d.resolve("c" + (k++));
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("A.java"), e.getValue());
            String r = compile(dir, "--release", "21", dir.resolve("A.java").toString());
            if (r.isEmpty() && e.getValue().contains("main(")) r = "컴파일 성공, 실행 → " + run(JAVA, "-cp", dir.toString(), "A").text();
            else if (r.isEmpty()) r = "컴파일 성공";
            System.out.println("  " + e.getKey() + " → " + r.replace(dir.resolve("A.java").toString(), "A.java"));
        }
        System.out.println();
    }

    // ---------- ⑤ 세대별 ZGC ----------

    static void generationalZgc() throws Exception {
        System.out.println("⑤ 세대별 ZGC(21, JEP 439) — 오래 사는 300MB + 짧게 사는 쓰레기 약 4GB, 힙 1GB");
        Path d = W.resolve("gen");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Gen.java"), """
                import java.lang.management.*;
                import java.util.*;
                public class Gen {
                    static Object sink;
                    public static void main(String[] a) {
                        List<byte[]> live = new ArrayList<>();
                        for (int i = 0; i < 300_000; i++) live.add(new byte[1000]);
                        long t = System.nanoTime();
                        for (long i = 0; i < 40_000_000L; i++) sink = new byte[96];
                        long ms = (System.nanoTime() - t) / 1_000_000;
                        StringBuilder sb = new StringBuilder();
                        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans())
                            if (b.getName().contains("Cycles")) sb.append(b.getName().replace("ZGC ", "")).append(' ').append(b.getCollectionCount()).append("번/").append(b.getCollectionTime()).append("ms  ");
                        System.out.print("할당 " + ms + "ms | " + sb.toString().strip() + " | 남은 객체 " + live.size());
                    }
                }
                """);
        compile(d, "--release", "21", d.resolve("Gen.java").toString());
        String[][] cases = {{"JDK 21 -XX:+UseZGC(비세대별)", J21, "-XX:+UseZGC"}, {"JDK 21 -XX:+UseZGC -XX:+ZGenerational", J21, "-XX:+UseZGC", "-XX:+ZGenerational"},
                {"JDK 25 -XX:+UseZGC(세대별만)", JAVA, "-XX:+UseZGC"}};
        for (int round = 0; round < 2; round++) {
            for (String[] c : cases) {
                if (!Files.exists(Path.of(c[1]))) continue;
                List<String> cmd = new ArrayList<>(List.of(c[1], "-Dstdout.encoding=UTF-8", "-Xmx1g"));
                cmd.addAll(Arrays.asList(c).subList(2, c.length));
                cmd.addAll(List.of("-cp", d.toString(), "Gen"));
                System.out.println("  " + (round + 1) + "회 " + c[0] + " → " + run(cmd).text());
            }
        }
        System.out.println();
    }

    // ---------- ⑥ 동적 에이전트 ----------

    static void dynamicAgent() throws Exception {
        System.out.println("⑥ 동적 에이전트 로딩 경고(21, JEP 451) — 실행 중인 자기 자신에게 에이전트를 붙여 보기");
        Path d = W.resolve("agent");
        Files.createDirectories(d.resolve("src"));
        Files.writeString(d.resolve("src/LabAgent.java"), """
                public class LabAgent {
                    public static void agentmain(String args, java.lang.instrument.Instrumentation inst) {
                        System.out.println("agentmain 실행됨, 재정의 지원 " + inst.isRedefineClassesSupported());
                    }
                }
                """);
        Files.writeString(d.resolve("src/Self.java"), """
                public class Self {
                    public static void main(String[] a) throws Exception {
                        var vm = com.sun.tools.attach.VirtualMachine.attach(String.valueOf(ProcessHandle.current().pid()));
                        vm.loadAgent(a[0]);
                        vm.detach();
                    }
                }
                """);
        Path cls = d.resolve("cls");
        compile(cls, "--release", "21", d.resolve("src/LabAgent.java").toString(), d.resolve("src/Self.java").toString());
        Files.writeString(d.resolve("manifest.txt"), "Agent-Class: LabAgent\n");
        Path jar = d.resolve("agent.jar");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cfm", jar.toString(), d.resolve("manifest.txt").toString(), "-C", cls.toString(), "LabAgent.class");
        for (String[] jvm : new String[][] {{"JDK 21", J21}, {"JDK 25", JAVA}}) {
            if (!Files.exists(Path.of(jvm[1]))) continue;
            for (String flag : List.of("", "-XX:+EnableDynamicAgentLoading")) {
                List<String> cmd = new ArrayList<>(List.of(jvm[1], "-Dstdout.encoding=UTF-8", "-Djdk.attach.allowAttachSelf=true"));
                if (!flag.isEmpty()) cmd.add(flag);
                cmd.addAll(List.of("-cp", cls.toString(), "Self", jar.toString()));
                List<String> ls = run(cmd).text().lines().toList();
                long warn = ls.stream().filter(l -> l.startsWith("WARNING")).count();
                String last = ls.stream().filter(l -> l.startsWith("WARNING: Dynamic")).findFirst().orElse("");
                System.out.println("  " + jvm[0] + (flag.isEmpty() ? " 기본" : " " + flag) + " → " + ls.stream().filter(l -> l.startsWith("agentmain")).findFirst().orElse("?")
                        + ", WARNING " + warn + "줄" + (last.isEmpty() ? "" : " (\"" + last.substring(9) + "\")"));
            }
        }
        System.out.println();
    }

    // ---------- ⑦ KEM ----------

    static void kem() throws Exception {
        System.out.println("⑦ 키 캡슐화 KEM API(21, JEP 452) — 받는 쪽 공개 키로 '비밀 + 캡슐'을 만들고, 받는 쪽은 캡슐에서 같은 비밀을 꺼내요");
        KeyPair receiver = KeyPairGenerator.getInstance("X25519").generateKeyPair();
        KEM kem = KEM.getInstance("DHKEM");
        KEM.Encapsulated enc = kem.newEncapsulator(receiver.getPublic()).encapsulate();
        SecretKey senderKey = enc.key();
        SecretKey receiverKey = kem.newDecapsulator(receiver.getPrivate()).decapsulate(enc.encapsulation());
        System.out.println("  캡슐 " + enc.encapsulation().length + "바이트, 비밀 키 " + senderKey.getEncoded().length + "바이트(" + senderKey.getAlgorithm() + "), 양쪽 키가 같은가? "
                + Arrays.equals(senderKey.getEncoded(), receiverKey.getEncoded()));
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
