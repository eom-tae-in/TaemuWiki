import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.constantpool.*;
import java.lang.classfile.instruction.*;
import java.lang.classfile.attribute.CodeAttribute;
import java.lang.constant.*;
import java.nio.file.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 17-08 GraalVM과 네이티브 이미지 — 이 환경엔 GraalVM이 없어서, ① JVM 쪽 기준선(시작·메모리), ② jlink로 줄인 런타임,
 * ③ 네이티브 이미지가 쓰는 '닫힌 세계' 도달성 분석을 장난감(RTA)으로 직접 돌려 무엇이 들어가고 빠지는지, ④ JVM이 실제로 로드한 것과 비교해요.
 *   javac -d out Native.java && java -Dstdout.encoding=UTF-8 -cp out Native
 */
public class Native {
    static Path work;
    static String bin(String t) { return Path.of(System.getProperty("java.home"), "bin", t).toString(); }
    record Run(List<String> out, double ms) {}
    static Run exec(List<String> cmd) throws Exception {
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).directory(work.toFile()).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return new Run(out, (System.nanoTime() - t) / 1e6);
    }
    static double median(List<String> cmd, int n) throws Exception {
        double[] t = new double[n];
        for (int i = 0; i < n; i++) t[i] = exec(cmd).ms();
        Arrays.sort(t);
        return t[n / 2];
    }
    static long dirSize(Path d) throws IOException { try (var s = Files.walk(d)) { return s.filter(Files::isRegularFile).mapToLong(p -> p.toFile().length()).sum(); } }

    public static void main(String[] a) throws Exception {
        work = Files.createTempDirectory("native");
        try {
            int rc = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", work.resolve("app").toString(),
                    Path.of("app", "NativeApp.java").toAbsolutePath().toString(), Path.of("Mem.java").toAbsolutePath().toString());
            if (rc != 0) throw new IllegalStateException("javac");
            baseline();
            jlink();
            closedWorld();
        } finally {
            try (var s = Files.walk(work)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
    }

    // =============== ① JVM 기준선 ===============
    static void baseline() throws Exception {
        System.out.println("① JVM 쪽 기준선 — 벽시계(11번 중앙값)와 최대 RSS(VmHWM)");
        String cp = work.resolve("app").toString();
        for (String[] c : new String[][] { { "Mem", "hello" }, { "Mem", "app" } }) {
            List<String> cmd = new ArrayList<>(List.of(bin("java"), "-cp", cp));
            cmd.addAll(List.of(c));
            double ms = median(cmd, 11);
            String rss = exec(cmd).out().stream().filter(l -> l.startsWith("RSS_KIB")).findFirst().map(l -> String.format("최대 RSS %,d KiB", Long.parseLong(l.substring(8).trim()))).orElse("?");
            System.out.printf("   %-26s %5.1f ms · %s%n", c[1].equals("hello") ? "hello 출력" : "NativeApp(리플렉션·프록시·람다)", ms, rss);
        }
        System.out.printf("   JDK 설치 크기(java.home) %,d MiB%n", dirSize(Path.of(System.getProperty("java.home"))) >> 20);
    }

    // =============== ② jlink ===============
    static void jlink() throws Exception {
        System.out.println("\n② jlink — 필요한 모듈만 담은 런타임 (OpenJDK 안에서 할 수 있는 '작게 만들기')");
        String cp = work.resolve("app").toString();
        Run deps = exec(List.of(bin("jdeps"), "--print-module-deps", "--ignore-missing-deps", work.resolve("app").toString()));
        String mods = deps.out().isEmpty() ? "java.base" : deps.out().get(deps.out().size() - 1).trim();
        System.out.println("   jdeps --print-module-deps → " + mods);
        Path rt = work.resolve("rt");
        Run jl = exec(List.of(bin("jlink"), "--add-modules", mods, "--strip-debug", "--no-header-files", "--no-man-pages", "--generate-cds-archive", "--output", rt.toString()));
        if (!Files.exists(rt.resolve("bin/java"))) { System.out.println("   jlink 실패: " + jl.out()); return; }
        System.out.printf("   jlink 출력: CDS 아카이브 만들기 중 경고 %d줄(java.base에 없는 로깅 클래스) · %s%n", jl.out().stream().filter(l -> l.contains("[warning]")).count(),
                jl.out().stream().filter(l -> l.contains("Created CDS")).findFirst().orElse(""));
        System.out.printf("   만든 런타임(--generate-cds-archive 포함) %,d MiB (JDK 전체 %,d MiB)%n", dirSize(rt) >> 20, dirSize(Path.of(System.getProperty("java.home"))) >> 20);
        double full = median(List.of(bin("java"), "-cp", cp, "Mem", "hello"), 11);
        double small = median(List.of(rt.resolve("bin/java").toString(), "-cp", cp, "Mem", "hello"), 11);
        System.out.printf("   hello: JDK 전체 %.1f ms · jlink 런타임 %.1f ms%n", full, small);
    }

    // =============== ③ 닫힌 세계 분석(RTA 장난감) ===============
    record M(String owner, String name, String desc) { String key() { return name + desc; } }
    static final Map<String, ClassModel> models = new HashMap<>();
    static final Set<String> missing = new TreeSet<>();
    static Path appDir;
    static ClassModel model(String internal) {
        if (models.containsKey(internal)) return models.get(internal);
        ClassModel cm = null;
        try {
            Path f = appDir.resolve(internal + ".class");
            byte[] b = Files.exists(f) ? Files.readAllBytes(f) : null;
            if (b == null) try (InputStream in = ClassLoader.getSystemResourceAsStream(internal + ".class")) { if (in != null) b = in.readAllBytes(); }
            if (b != null) cm = ClassFile.of().parse(b);
            else missing.add(internal);
        } catch (Exception e) { missing.add(internal); }
        models.put(internal, cm);
        return cm;
    }
    static final Map<String, Set<String>> supersCache = new HashMap<>();
    static Set<String> supers(String c) {
        Set<String> s = supersCache.get(c);
        if (s != null) return s;
        s = new HashSet<>();
        s.add(c);
        ClassModel cm = model(c);
        if (cm != null) for (String p : parents(cm)) s.addAll(supers(p));
        supersCache.put(c, s);
        return s;
    }
    static List<String> parents(ClassModel cm) {
        List<String> l = new ArrayList<>();
        cm.superclass().ifPresent(sc -> l.add(sc.asInternalName()));
        for (ClassEntry i : cm.interfaces()) l.add(i.asInternalName());
        return l;
    }
    static MethodModel find(ClassModel cm, String name, String desc) {
        for (MethodModel m : cm.methods()) if (m.methodName().stringValue().equals(name) && m.methodType().stringValue().equals(desc)) return m;
        return null;
    }
    /** owner부터 위로 올라가며 실제 구현을 찾음(클래스 → 상위 클래스 → 인터페이스의 default) */
    static M resolve(String owner, String name, String desc) {
        for (String c = owner; c != null; ) {
            ClassModel cm = model(c);
            if (cm == null) return null;
            MethodModel m = find(cm, name, desc);
            if (m != null && (m.flags().flagsMask() & ClassFile.ACC_ABSTRACT) == 0) return new M(c, name, desc);
            c = cm.superclass().map(ClassEntry::asInternalName).orElse(null);
        }
        for (String s : supers(owner)) {
            ClassModel cm = model(s);
            if (cm == null || (cm.flags().flagsMask() & ClassFile.ACC_INTERFACE) == 0) continue;
            MethodModel m = find(cm, name, desc);
            if (m != null && m.code().isPresent()) return new M(s, name, desc);
        }
        return null;
    }

    static final Set<M> reached = new LinkedHashSet<>();
    static final Deque<M> work_ = new ArrayDeque<>();
    static final Set<String> instantiated = new LinkedHashSet<>();
    static final Set<String> initialized = new HashSet<>();
    static final Map<String, Set<String>> vcalls = new HashMap<>();   // 메서드 키 → 선언 타입들
    static final List<String> dynamic = new ArrayList<>();
    static final Set<String> extraRoots = new LinkedHashSet<>();

    static void reach(M m) { if (m != null && reached.add(m)) work_.add(m); }
    static void init(String c) {
        if (!initialized.add(c)) return;
        ClassModel cm = model(c);
        if (cm == null) return;
        cm.superclass().ifPresent(sc -> init(sc.asInternalName()));
        if (find(cm, "<clinit>", "()V") != null) reach(new M(c, "<clinit>", "()V"));
    }
    static void instantiate(String c) {
        if (!instantiated.add(c)) return;
        init(c);
        for (String s : supers(c)) {
            ClassModel cm = model(s);
            if (cm == null) continue;
            for (MethodModel mm : cm.methods()) {
                String k = mm.methodName().stringValue() + mm.methodType().stringValue();
                Set<String> owners = vcalls.get(k);
                if (owners == null) continue;
                for (String o : owners) if (supers(c).contains(o)) reach(resolve(c, mm.methodName().stringValue(), mm.methodType().stringValue()));
            }
        }
    }
    static void vcall(String owner, String name, String desc) {
        String k = name + desc;
        if (!vcalls.computeIfAbsent(k, x -> new HashSet<>()).add(owner)) return;
        for (String t : List.copyOf(instantiated)) if (supers(t).contains(owner)) reach(resolve(t, name, desc));
    }
    static void analyze(M m) {
        ClassModel cm = model(m.owner());
        if (cm == null) return;
        MethodModel mm = find(cm, m.name(), m.desc());
        if (mm == null || mm.code().isEmpty()) return;
        String lastString = null;
        for (CodeElement e : mm.code().get()) {
            String constant = null;
            switch (e) {
                case InvokeInstruction ii -> {
                    String o = ii.owner().asInternalName(), n = ii.name().stringValue(), d = ii.type().stringValue();
                    if (o.equals("java/lang/Class") && n.equals("forName")) {
                        boolean known = lastString != null;
                        dynamic.add(where(m) + " Class.forName(" + (known ? "\"" + lastString + "\"" : "변수") + ")");
                        if (known) { String c = lastString.replace('.', '/'); instantiate(c); reach(resolve(c, "<init>", "()V")); }
                    }
                    if (o.equals("java/lang/reflect/Proxy") && n.equals("newProxyInstance")) dynamic.add(where(m) + " Proxy.newProxyInstance");
                    if (o.equals("java/lang/reflect/Method") && n.equals("invoke")) dynamic.add(where(m) + " Method.invoke");
                    if (o.equals("java/lang/Class") && (n.equals("getResource") || n.equals("getResourceAsStream"))) dynamic.add(where(m) + " Class." + n + (lastString != null ? "(\"" + lastString + "\")" : ""));
                    switch (ii.opcode()) {
                        case INVOKESTATIC -> { init(o); reach(resolve(o, n, d)); }
                        case INVOKESPECIAL -> reach(resolve(o, n, d));
                        default -> vcall(o, n, d);
                    }
                }
                case NewObjectInstruction no -> instantiate(no.className().asInternalName());
                case FieldInstruction fi -> { if (fi.opcode() == Opcode.GETSTATIC || fi.opcode() == Opcode.PUTSTATIC) init(fi.owner().asInternalName()); }
                case InvokeDynamicInstruction id -> {
                    for (ConstantDesc arg : id.bootstrapArgs())
                        if (arg instanceof DirectMethodHandleDesc mh) {
                            String o = mh.owner().descriptorString(); o = o.substring(1, o.length() - 1);
                            reach(resolve(o, mh.methodName(), mh.lookupDescriptor()));
                        }
                }
                case ConstantInstruction.LoadConstantInstruction lc -> { if (lc.constantValue() instanceof String s) constant = s; }
                default -> { }
            }
            if (e instanceof Instruction) lastString = constant;
        }
    }
    static String where(M m) { return m.owner().replace('/', '.') + "." + m.name(); }
    static void run(String main) {
        init(main);
        reach(new M(main, "main", "([Ljava/lang/String;)V"));
        for (String r : extraRoots) { instantiate(r); reach(resolve(r, "<init>", "()V")); }
        while (!work_.isEmpty()) analyze(work_.poll());
    }
    static void reset() { models.clear(); missing.clear(); supersCache.clear(); reached.clear(); work_.clear(); instantiated.clear(); initialized.clear(); vcalls.clear(); dynamic.clear(); }

    static void closedWorld() throws Exception {
        System.out.println("\n③ 닫힌 세계 분석(장난감 RTA) — main에서 출발해 '정적으로 닿는' 메서드만 모음");
        appDir = work.resolve("app");
        long t = System.nanoTime();
        run("NativeApp");
        double ms = (System.nanoTime() - t) / 1e6;
        Map<Boolean, List<M>> split = reached.stream().collect(Collectors.partitioningBy(m -> m.owner().startsWith("NativeApp")));
        Set<String> types = reached.stream().map(M::owner).collect(Collectors.toCollection(TreeSet::new));
        long bytes = reached.stream().mapToLong(m -> { ClassModel cm = model(m.owner()); MethodModel mm = cm == null ? null : find(cm, m.name(), m.desc());
            return mm == null ? 0 : mm.code().map(c -> (long) ((CodeAttribute) c).codeLength()).orElse(0L); }).sum();
        System.out.printf("   분석 %.0f ms · 닿는 메서드 %,d개(앱 %d · JDK %,d) · 타입 %,d개 · 바이트코드 %,d KiB · 객체가 만들어지는 타입 %,d개%n", ms, reached.size(),
                split.get(true).size(), split.get(false).size(), types.size(), bytes >> 10, instantiated.size());
        System.out.println("   앱 클래스: " + Stream.of("NativeApp$Hello", "NativeApp$Rare", "NativeApp$Unused", "NativeApp$PluginA", "NativeApp$PluginB")
                .map(c -> c.substring(10) + (types.contains(c) ? " 포함" : " 빠짐")).collect(Collectors.joining(" · ")));
        System.out.println("   람다 몸체: " + split.get(true).stream().filter(m -> m.name().startsWith("lambda$")).map(M::name).toList());
        System.out.println("   동적 기능 호출 지점(네이티브 이미지라면 설정이 필요할 수 있는 곳):");
        dynamic.stream().filter(s -> s.startsWith("NativeApp")).distinct().forEach(s -> System.out.println("     " + s));
        System.out.printf("   JDK 안의 동적 기능 호출 지점 %,d곳 (예: %s)%n", dynamic.stream().filter(s -> !s.startsWith("NativeApp")).distinct().count(),
                dynamic.stream().filter(s -> !s.startsWith("NativeApp")).distinct().limit(2).toList());

        reset();
        extraRoots.add("NativeApp$PluginB");                                  // reachability-metadata.json에 적는 것과 같은 효과
        run("NativeApp");
        Set<String> types2 = reached.stream().map(M::owner).collect(Collectors.toSet());
        System.out.printf("   PluginB를 '설정'으로 등록하면: PluginB %s · 메서드 %,d개%n", types2.contains("NativeApp$PluginB") ? "포함" : "빠짐", reached.size());
        extraRoots.clear();

        System.out.println("\n④ JVM은 실제로 무엇을 로드했나 — -Xlog:class+load (열린 세계: 실행한 길만, 필요할 때)");
        Run r = exec(List.of(bin("java"), "-Xlog:class+load", "-cp", appDir.toString(), "NativeApp"));
        List<String> loaded = r.out().stream().filter(l -> l.contains("[class,load]")).map(l -> l.replaceAll(".*\\[class,load\\] (\\S+) .*", "$1")).toList();
        System.out.printf("   로드한 클래스 %,d개 · 앱 클래스 %s%n", loaded.size(), loaded.stream().filter(c -> c.startsWith("NativeApp")).toList());
        System.out.printf("   실행 중에 만든 클래스(프록시·람다 등) %d개: %s%n", loaded.stream().filter(c -> c.contains("$Proxy") || c.contains("$$Lambda")).count(),
                loaded.stream().filter(c -> c.contains("$Proxy") || c.contains("$$Lambda")).limit(3).toList());
    }
}
