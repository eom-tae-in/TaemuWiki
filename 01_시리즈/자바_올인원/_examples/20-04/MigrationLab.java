import java.io.*;
import java.lang.module.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 20-04 모듈 마이그레이션 — 클래스 경로 앱과 평범한 JAR들을 모듈 세계로
 *   ① 자동 모듈: 파일 이름에서 이름 만들기, Automatic-Module-Name, 이름을 못 만드는 경우
 *   ② 이름 있는 모듈 → 자동 모듈 → 클래스 경로 (다리 역할)
 *   ③ 자동 모듈끼리 분할 패키지
 *   ④ JDK 내부 API: 컴파일·실행 오류, --add-exports / --add-opens, sun.misc.Unsafe 경고
 *   ⑤ jdeps: --jdk-internals, --print-module-deps, --generate-module-info
 *   ⑥ 사라진 Java EE 모듈, --add-reads, --patch-module
 *   java -Dstdout.encoding=UTF-8 MigrationLab.java
 */
public class MigrationLab {
    static final Path W = Path.of("work");
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow(), JAR = ToolProvider.findFirst("jar").orElseThrow(),
            JDEPS = ToolProvider.findFirst("jdeps").orElseThrow();
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        automatic();
        bridge();
        splitAutomatic();
        internals();
        jdeps();
        removedAndPatch();
    }

    // ── ① 자동 모듈 이름 ──────────────────────────────────
    static void automatic() throws Exception {
        System.out.println("① 자동 모듈 — 모듈 경로에 놓인 평범한 JAR");
        write("lib/textutil/src/com/acme/text/Words.java", "package com.acme.text; public class Words { public static String shout(String s) { return s.toUpperCase() + \"!\"; } }");
        write("lib/textutil/src/com/acme/text/impl/Engine.java", "package com.acme.text.impl; public class Engine { }");
        compile("-d", W.resolve("lib/textutil/cls").toString(), W.resolve("lib/textutil/src/com/acme/text/Words.java").toString(), W.resolve("lib/textutil/src/com/acme/text/impl/Engine.java").toString());
        Path mp = W.resolve("mp");
        Files.createDirectories(mp);
        String[] names = { "acme-text-utils-2.3.1.jar", "acme_text-1.0-SNAPSHOT.jar", "text.jar", "1st-lib.jar" };
        for (String n : names) jar(mp.resolve(n), W.resolve("lib/textutil/cls"), null);
        jar(mp.resolve("named-by-manifest-9.9.jar"), W.resolve("lib/textutil/cls"), "Automatic-Module-Name: com.acme.text\n");
        for (Path j : Files.list(mp).sorted().toList()) {
            try {
                ModuleDescriptor d = ModuleFinder.of(j).findAll().iterator().next().descriptor();
                System.out.printf("   %-34s → 이름 %-18s 버전 %-12s 자동? %s · 패키지 %s%n", j.getFileName(), d.name(), d.rawVersion().orElse("-"), d.isAutomatic(), new TreeSet<>(d.packages()));
            } catch (FindException e) {
                System.out.printf("   %-34s → %s%n", j.getFileName(), e.getCause() != null ? e.getCause().getMessage() : e.getMessage());
            }
        }
        Files.delete(mp.resolve("1st-lib.jar"));
        Files.delete(mp.resolve("acme_text-1.0-SNAPSHOT.jar"));
        Files.delete(mp.resolve("text.jar"));
        Files.delete(mp.resolve("acme-text-utils-2.3.1.jar"));
        run("java --module-path mp --describe-module com.acme.text", "--module-path", "mp", "--describe-module", "com.acme.text");
    }

    // ── ② 다리 ─────────────────────────────────────────────
    static void bridge() throws Exception {
        System.out.println("\n② 이름 있는 모듈 → 자동 모듈 → 클래스 경로");
        write("cp/src/com/acme/legacy/Old.java", "package com.acme.legacy; public class Old { public static String tag() { return \"(클래스 경로의 Old)\"; } }");
        compile("-d", W.resolve("cp/cls").toString(), W.resolve("cp/src/com/acme/legacy/Old.java").toString());
        // 자동 모듈 com.acme.fmt 는 클래스 경로의 com.acme.legacy.Old 를 씀
        write("fmt/src/com/acme/fmt/Fmt.java", "package com.acme.fmt; public class Fmt { public static String wrap(String s) { return \"[\" + s + \"] \" + com.acme.legacy.Old.tag(); } }");
        compile("-cp", W.resolve("cp/cls").toString(), "-d", W.resolve("fmt/cls").toString(), W.resolve("fmt/src/com/acme/fmt/Fmt.java").toString());
        jar(W.resolve("mp/acme-fmt-1.0.jar"), W.resolve("fmt/cls"), null);
        write("app/src/shop.app/module-info.java", "module shop.app { requires com.acme.text; requires acme.fmt; }");
        write("app/src/shop.app/shop/app/Main.java", """
                package shop.app;
                public class Main {
                    public static void main(String[] a) {
                        System.out.println("   " + com.acme.fmt.Fmt.wrap(com.acme.text.Words.shout("hello")));
                        Module fmt = com.acme.fmt.Fmt.class.getModule();
                        System.out.println("   acme.fmt 자동? " + fmt.getDescriptor().isAutomatic() + " · 이름 없는 모듈을 읽음? " + fmt.canRead(Main.class.getClassLoader().getUnnamedModule())
                                + " · 나(shop.app)는 이름 없는 모듈을 읽음? " + Main.class.getModule().canRead(Main.class.getClassLoader().getUnnamedModule()));
                    }
                }
                """);
        compile("--module-path", W.resolve("mp").toString(), "-d", W.resolve("app/out").toString(), "--module-source-path", W.resolve("app/src").toString(), "--module", "shop.app");
        run("java -p mp:app/out -cp cp/cls -m shop.app/shop.app.Main", "-Dstdout.encoding=UTF-8", "-p", "mp" + File.pathSeparator + "app/out", "-cp", "cp/cls", "-m", "shop.app/shop.app.Main");
        run("클래스 경로(cp/cls) 없이", "-Dstdout.encoding=UTF-8", "-p", "mp" + File.pathSeparator + "app/out", "-m", "shop.app/shop.app.Main");
    }

    // ── ③ 자동 모듈끼리 분할 패키지 ──────────────────────────
    static void splitAutomatic() throws Exception {
        System.out.println("\n③ 분할 패키지 — 두 JAR이 같은 패키지 javax.annotation을 가짐");
        write("split1/src/javax/annotation/Nonnull.java", "package javax.annotation; public @interface Nonnull {}");
        write("split2/src/javax/annotation/CheckForNull.java", "package javax.annotation; public @interface CheckForNull {}");
        compile("-d", W.resolve("split1/cls").toString(), W.resolve("split1/src/javax/annotation/Nonnull.java").toString());
        compile("-d", W.resolve("split2/cls").toString(), W.resolve("split2/src/javax/annotation/CheckForNull.java").toString());
        Path smp = W.resolve("smp");
        Files.createDirectories(smp);
        jar(smp.resolve("jsr305-3.0.2.jar"), W.resolve("split1/cls"), null);
        jar(smp.resolve("annotations-api-1.3.jar"), W.resolve("split2/cls"), null);
        Files.copy(W.resolve("mp/named-by-manifest-9.9.jar"), smp.resolve("named-by-manifest-9.9.jar"));
        run("둘 다 모듈 경로에 (--add-modules ALL-MODULE-PATH)", "-p", "smp", "--add-modules", "ALL-MODULE-PATH", "--version");
        run("클래스 경로에 두면", "-cp", "smp/jsr305-3.0.2.jar" + File.pathSeparator + "smp/annotations-api-1.3.jar", "--version");
    }

    // ── ④ JDK 내부 API ─────────────────────────────────────
    static void internals() throws Exception {
        System.out.println("\n④ JDK 내부 API");
        String src = """
                public class Internal {
                    public static void main(String[] a) throws Exception {
                        var u = jdk.internal.misc.Unsafe.getUnsafe();
                        System.out.println("   jdk.internal.misc.Unsafe 주소 크기 " + u.addressSize());
                    }
                }
                """;
        write("int/src/Internal.java", src);
        System.out.println("   [컴파일] 그냥:");
        compileExpectFail("-d", W.resolve("int/cls").toString(), W.resolve("int/src/Internal.java").toString());
        compile("--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED", "-d", W.resolve("int/cls").toString(), W.resolve("int/src/Internal.java").toString());
        System.out.println("   [컴파일] --add-exports java.base/jdk.internal.misc=ALL-UNNAMED → 성공");
        run("실행 (옵션 없이)", "-cp", "int/cls", "Internal");
        run("실행 --add-exports java.base/jdk.internal.misc=ALL-UNNAMED", "-Dstdout.encoding=UTF-8", "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED", "-cp", "int/cls", "Internal");
        write("int/src/Legacy.java", """
                import java.lang.reflect.Field;
                public class Legacy {
                    public static void main(String[] a) throws Exception {
                        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                        f.setAccessible(true);
                        sun.misc.Unsafe u = (sun.misc.Unsafe) f.get(null);
                        System.out.println("   sun.misc.Unsafe(jdk.unsupported 모듈) 얻기 성공");
                        long addr = u.allocateMemory(16);
                        u.putLong(addr, 42L);
                        System.out.println("   allocateMemory·putLong·getLong → " + u.getLong(addr));
                        u.freeMemory(addr);
                    }
                }
                """);
        compile("-d", W.resolve("int/cls").toString(), W.resolve("int/src/Legacy.java").toString());
        run("sun.misc.Unsafe의 메모리 접근 메서드 (JDK 24+ 경고)", "-Dstdout.encoding=UTF-8", "-cp", "int/cls", "Legacy");
    }

    // ── ⑤ jdeps ────────────────────────────────────────────
    static void jdeps() throws Exception {
        System.out.println("\n⑤ jdeps");
        jar(W.resolve("legacy-app.jar"), W.resolve("int/cls"), null);
        System.out.println("   $ jdeps --jdk-internals legacy-app.jar");
        tool(JDEPS, "--jdk-internals", "--multi-release", "25", W.resolve("legacy-app.jar").toString()).lines().filter(l -> !l.isBlank()).limit(12)
                .forEach(l -> System.out.println("     " + l.replace(W.toString() + "/", "")));
        System.out.println("   $ jdeps --print-module-deps --ignore-missing-deps legacy-app.jar → " + tool(JDEPS, "--print-module-deps", "--ignore-missing-deps", W.resolve("legacy-app.jar").toString()).strip());
        System.out.println("   $ jdeps --generate-module-info gen mp/named-by-manifest-9.9.jar");
        String g = tool(JDEPS, "--generate-module-info", W.resolve("gen").toString(), W.resolve("mp/named-by-manifest-9.9.jar").toString());
        g.lines().filter(l -> !l.isBlank()).forEach(l -> System.out.println("     " + l.replace(W.toAbsolutePath().toString() + "/", "").replace(W.toString() + "/", "")));
        try (Stream<Path> s = Files.walk(W.resolve("gen"))) {
            for (Path p : s.filter(p -> p.getFileName().toString().equals("module-info.java")).toList())
                Files.readString(p).lines().forEach(l -> System.out.println("       | " + l));
        }
    }

    // ── ⑥ 사라진 모듈, --add-reads, --patch-module ──────────
    static void removedAndPatch() throws Exception {
        System.out.println("\n⑥ 사라진 Java EE 모듈 · --add-reads · --patch-module");
        write("ee/src/Jaxb.java", "public class Jaxb { public static void main(String[] a) { System.out.println(javax.xml.bind.DatatypeConverter.printHexBinary(new byte[] { 1, 2 })); } }");
        System.out.println("   [컴파일] javax.xml.bind (JDK 11에서 제거):");
        compileExpectFail("-d", W.resolve("ee/cls").toString(), W.resolve("ee/src/Jaxb.java").toString());
        // --add-reads: 이름 있는 모듈 shop.app2가 클래스 경로의 Old를 쓰기
        write("reads/src/shop.app2/module-info.java", "module shop.app2 { }");
        write("reads/src/shop.app2/shop/app2/Main.java", "package shop.app2; public class Main { public static void main(String[] a) { System.out.println(\"   \" + com.acme.legacy.Old.tag()); } }");
        System.out.println("   [컴파일] 이름 있는 모듈이 클래스 경로의 Old를 쓰면:");
        compileExpectFail("-cp", W.resolve("cp/cls").toString(), "-d", W.resolve("reads/out").toString(), "--module-source-path", W.resolve("reads/src").toString(), "--module", "shop.app2");
        compile("--add-reads", "shop.app2=ALL-UNNAMED", "-cp", W.resolve("cp/cls").toString(), "-d", W.resolve("reads/out").toString(), "--module-source-path", W.resolve("reads/src").toString(), "--module", "shop.app2");
        System.out.println("   [컴파일] --add-reads shop.app2=ALL-UNNAMED → 성공");
        run("실행 --add-reads shop.app2=ALL-UNNAMED", "-Dstdout.encoding=UTF-8", "--add-reads", "shop.app2=ALL-UNNAMED", "-p", "reads/out", "-cp", "cp/cls", "-m", "shop.app2/shop.app2.Main");
        run("실행 (옵션 없이)", "-Dstdout.encoding=UTF-8", "-p", "reads/out", "-cp", "cp/cls", "-m", "shop.app2/shop.app2.Main");
        // --patch-module: 화이트박스 테스트처럼 모듈 안 패키지에 클래스를 끼워 넣기
        write("patch/src/com/acme/text/WordsProbe.java", "package com.acme.text; public class WordsProbe { public static void main(String[] a) { System.out.println(\"   패치된 클래스가 \" + WordsProbe.class.getModule() + \" 안에서 실행: \" + Words.shout(\"hi\")); } }");
        compile("--patch-module", "com.acme.text=" + W.resolve("patch/src"), "--module-path", W.resolve("mp").toString(), "--add-modules", "com.acme.text",
                "-d", W.resolve("patch/cls").toString(), W.resolve("patch/src/com/acme/text/WordsProbe.java").toString());
        run("java --patch-module com.acme.text=patch/cls -p mp -m com.acme.text/com.acme.text.WordsProbe", "-Dstdout.encoding=UTF-8",
                "--patch-module", "com.acme.text=patch/cls", "-p", "mp", "-m", "com.acme.text/com.acme.text.WordsProbe");
    }

    // ── 도우미 ─────────────────────────────────────────────
    static void write(String rel, String content) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, content); }
    static void jar(Path out, Path dir, String manifest) throws IOException {
        List<String> args = new ArrayList<>(List.of("--create", "--file", out.toString()));
        if (manifest != null) { Path mf = W.resolve("tmp.mf"); Files.writeString(mf, manifest); args.addAll(List.of("--manifest", mf.toString())); }
        args.addAll(List.of("-C", dir.toString(), "."));
        if (JAR.run(System.out, System.err, args.toArray(String[]::new)) != 0) throw new IllegalStateException("jar " + out);
    }
    static void compile(String... args) {
        StringWriter out = new StringWriter();
        if (JAVAC.run(new PrintWriter(out), new PrintWriter(out), args) != 0) throw new IllegalStateException(out.toString());
    }
    static void compileExpectFail(String... args) {
        StringWriter out = new StringWriter();
        int rc = JAVAC.run(new PrintWriter(out), new PrintWriter(out), args);
        System.out.println("     javac 종료 코드 " + rc);
        out.toString().lines().filter(l -> l.contains("error:") || l.strip().startsWith("(package")).limit(3)
                .forEach(l -> System.out.println("     " + l.replace(W.toAbsolutePath().toString() + "/", "").replace(W + "/", "")));
    }
    static String tool(ToolProvider t, String... args) {
        StringWriter out = new StringWriter();
        t.run(new PrintWriter(out), new PrintWriter(out), args);
        return out.toString();
    }
    static void run(String label, String... args) throws Exception {
        System.out.println("   $ " + label);
        List<String> cmd = new ArrayList<>(List.of(JAVA));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        out.lines().filter(l -> !l.startsWith("Picked up") && !l.strip().startsWith("at ") && !l.strip().startsWith("...") && !l.isBlank()).limit(7)
                .forEach(l -> System.out.println("     " + l.replace(W.toAbsolutePath().toString(), "work").replaceAll("@(0x)?[0-9a-f]{5,}", "@…")));
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
