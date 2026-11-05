import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import javax.tools.*;

/**
 * 15-08 클래스 로딩 과정 — 로딩·링킹(검증·준비·해석)·초기화를 로그로 보기, 지연 해석과 검증기의 로딩,
 * 초기화 교착, 검증과 AOT 캐시의 비용.
 *   javac -d out LoadingDemo.java && java -Dstdout.encoding=UTF-8 -cp out LoadingDemo
 */
public class LoadingDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        Path work = Files.createTempDirectory("loading");
        stages(work);
        lazy(work);
        deadlock(work);
        cost(work);
    }

    static void compile(Path out, Path... srcs) {
        List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", out.toString(), "-cp", out.toString()));
        for (Path s : srcs) args.add(s.toString());
        int rc = ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new));
        if (rc != 0) throw new IllegalStateException("javac 실패");
    }
    static List<String> run(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd)); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }

    // ───────────── ① 로그로 보는 다섯 단계 ─────────────
    static final String L_SRC = """
            public class L {
                static int log(String s) { System.out.println("  [초기화] " + s); return 1; }
                interface I { int X = log("I (추상 메서드만)"); void m(); }
                interface J { int Y = log("J (default 메서드 있음)"); default void d() { } }
                static class Base { static { log("Base"); } }
                static class Sub extends Base implements I, J { static { log("Sub"); } public void m() { } }
                public static void main(String[] a) throws Exception {
                    System.out.println("1) Class.forName(\\"L$Sub\\", false, …)  — 초기화하지 말고 로딩만");
                    Class<?> c = Class.forName("L$Sub", false, L.class.getClassLoader());
                    System.out.println("2) new Sub()");
                    new Sub();
                    System.out.println("3) I.X 읽기");
                    System.out.println("  I.X = " + I.X);
                }
            }
            """;
    static void stages(Path work) throws Exception {
        System.out.println("① -Xlog:class+load,class+init 로 본 로딩 → 검증 → 초기화");
        Path d = Files.createDirectories(work.resolve("stages"));
        Files.writeString(d.resolve("L.java"), L_SRC);
        compile(d, d.resolve("L.java"));
        for (String l : run(JAVA, "-Xlog:class+load=info,class+init=info", "-cp", d.toString(), "L")) {
            if (l.contains("L$") || l.matches("^\\d\\).*") || l.contains("[초기화]") || l.contains("I.X ="))
                System.out.println("   " + l.replaceAll("\\[\\d+\\.\\d+s\\]\\[info\\s*\\]", "").replaceAll(" source: file:.*", " (클래스패스)").replaceAll(" \\(0x[0-9a-f]+\\)", ""));
        }
    }

    // ───────────── ② 지연 해석 vs 검증기가 미리 로딩하는 경우 ─────────────
    static void lazy(Path work) throws Exception {
        System.out.println("② 없는 클래스를 가리키는 코드 — 그 줄을 실행할 때 터질까, 미리 터질까");
        Path d = Files.createDirectories(work.resolve("lazy"));
        Files.writeString(d.resolve("Base.java"), "public class Base { }");
        Files.writeString(d.resolve("Gone.java"), "public class Gone extends Base { }");
        Files.writeString(d.resolve("GoneToo.java"), "public class GoneToo { }");
        Files.writeString(d.resolve("Lazy.java"), """
                public class Lazy {
                    static Object asObject(boolean b) { if (b) return new GoneToo(); return "없음"; }
                    public static void main(String[] a) {
                        try { System.out.println("Lazy.asObject(false) → " + asObject(false)); System.out.println("Lazy.asObject(true) → " + asObject(true)); }
                        catch (Throwable t) { System.out.println("  → " + t); }
                        try { System.out.println("Strict.asBase(false) 부르기"); System.out.println("  → " + Strict.asBase(false)); }
                        catch (Throwable t) { System.out.println("  → " + t); }
                    }
                }
                class Strict {
                    static Base asBase(boolean b) { if (b) return new Gone(); return null; }
                }
                """);
        compile(d, d.resolve("Base.java"), d.resolve("Gone.java"), d.resolve("GoneToo.java"), d.resolve("Lazy.java"));
        Files.delete(d.resolve("Gone.class"));
        Files.delete(d.resolve("GoneToo.class"));
        for (String l : run(JAVA, "-cp", d.toString(), "Lazy")) System.out.println("   " + l);
    }

    // ───────────── ③ 초기화 교착 ─────────────
    static void deadlock(Path work) throws Exception {
        System.out.println("③ 서로의 static 초기화를 기다리는 두 스레드");
        Path d = Files.createDirectories(work.resolve("dead"));
        Files.writeString(d.resolve("Dead.java"), """
                public class Dead {
                    static class A { static final Object X; static { sleep(); X = B.Y; } }
                    static class B { static final Object Y; static { sleep(); Y = A.X; } }
                    static void sleep() { try { Thread.sleep(300); } catch (InterruptedException e) { } }
                    public static void main(String[] a) throws Exception {
                        Thread t1 = new Thread(() -> System.out.println(A.X), "init-A");
                        Thread t2 = new Thread(() -> System.out.println(B.Y), "init-B");
                        t1.setDaemon(true); t2.setDaemon(true); t1.start(); t2.start();
                        Thread.sleep(1500);
                        System.out.println("1.5초 뒤 상태: init-A " + t1.getState() + " · init-B " + t2.getState());
                        Process p = new ProcessBuilder(System.getProperty("java.home") + "/bin/jcmd", "" + ProcessHandle.current().pid(), "Thread.print").redirectErrorStream(true).start();
                        String dump = new String(p.getInputStream().readAllBytes()); p.waitFor();
                        for (String blk : dump.split("\\n\\n")) if (blk.contains("\\"init-")) blk.lines().skip(1).limit(3).forEach(x -> System.out.println("  " + x.strip()));
                        System.out.println("덤프의 교착 보고? " + dump.contains("Found one Java-level deadlock") + " · findDeadlockedThreads() = " + java.lang.management.ManagementFactory.getThreadMXBean().findDeadlockedThreads());
                    }
                }
                """);
        compile(d, d.resolve("Dead.java"));
        for (String l : run(JAVA, "-cp", d.toString(), "Dead")) System.out.println("   " + l);
    }

    // ───────────── ④ 클래스 2,000개를 올리는 비용 ─────────────
    static void cost(Path work) throws Exception {
        System.out.println("④ 작은 클래스 2,000개를 로딩·초기화하는 시간 (새 JVM, 3번 중 가운데)");
        Path d = Files.createDirectories(work.resolve("many"));
        Path src = Files.createDirectories(d.resolve("src/gen"));
        List<Path> files = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            Path f = src.resolve("C" + i + ".java");
            Files.writeString(f, "package gen; public class C" + i + " { static int v = " + i + "; public static int f(int x) { int s = 0; for (int k = 0; k < x; k++) { if (k % 3 == 0) s += k; else s -= 1; } return s + v; } public String toString() { return \"C" + i + "\" + v; } }");
            files.add(f);
        }
        Path main = d.resolve("src/Main.java");
        Files.writeString(main, "public class Main { public static void main(String[] a) throws Exception { long t0 = System.nanoTime(); long s = 0; for (int i = 0; i < 2000; i++) { Class<?> c = Class.forName(\"gen.C\" + i); s += (int) c.getMethod(\"f\", int.class).invoke(null, 3); } System.out.println((System.nanoTime() - t0) / 1_000_000 + \" \" + s); } }");
        files.add(main);
        Path classes = Files.createDirectories(d.resolve("classes"));
        compile(classes, files.toArray(Path[]::new));
        Path jar = d.resolve("app.jar");
        try (JarOutputStream jo = new JarOutputStream(Files.newOutputStream(jar)); var walk = Files.walk(classes)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                jo.putNextEntry(new JarEntry(classes.relativize(p).toString().replace('\\', '/')));
                jo.write(Files.readAllBytes(p));
                jo.closeEntry();
            }
        }
        Path aot = d.resolve("app.aot");
        run(JAVA, "-XX:AOTCacheOutput=" + aot, "-cp", jar.toString(), "Main");    // 학습 실행 → 끝날 때 캐시 생성 (JEP 514)
        String[][] variants = { { "기본" }, { "검증 끄기(진단용)", "-XX:+UnlockDiagnosticVMOptions", "-XX:-BytecodeVerificationRemote" },
                { "JDK CDS도 끄기", "-Xshare:off" }, { "AOT 캐시 사용", "-XX:AOTCache=" + aot } };
        for (String[] v : variants) {
            List<Long> in = new ArrayList<>(), wall = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                List<String> cmd = new ArrayList<>(List.of(JAVA));
                cmd.addAll(Arrays.asList(v).subList(1, v.length));
                cmd.addAll(List.of("-cp", jar.toString(), "Main"));
                long t0 = System.nanoTime();
                String out = run(cmd.toArray(String[]::new)).stream().filter(l -> l.matches("\\d+ \\d+")).findFirst().orElse("-1 0");
                wall.add((System.nanoTime() - t0) / 1_000_000);
                in.add(Long.parseLong(out.split(" ")[0]));
            }
            Collections.sort(in); Collections.sort(wall);
            System.out.printf("   %-18s 프로그램 안에서 잰 시간 %4d ms · 프로세스 전체 %4d ms%n", v[0], in.get(1), wall.get(1));
        }
        System.out.printf("   (AOT 캐시 파일 %,d KiB, 학습 실행 한 번으로 생성)%n", Files.size(aot) / 1024);
    }
}
