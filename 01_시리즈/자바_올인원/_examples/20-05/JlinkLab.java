import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 20-05 jlink·jpackage
 *   ① 런타임 크기: JDK 전체 vs java.base vs 옵션별   ② 맞춤 런타임에서 앱 돌리기 — 빠진 모듈
 *   ③ 서비스로만 쓰이는 모듈: 한국어 날짜(jdk.localedata)·EUC-KR(jdk.charsets)   ④ 모듈 앱 + --launcher, 자동 모듈 거부
 *   ⑤ 시작 시간: JDK vs 맞춤 런타임(CDS 유무)   ⑥ jpackage app-image / deb
 *   java -Dstdout.encoding=UTF-8 JlinkLab.java
 */
public class JlinkLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow(), JLINK = ToolProvider.findFirst("jlink").orElseThrow(),
            JDEPS = ToolProvider.findFirst("jdeps").orElseThrow(), JPACKAGE = ToolProvider.findFirst("jpackage").orElseThrow(), JAR = ToolProvider.findFirst("jar").orElseThrow();
    static final Path JHOME = Path.of(System.getProperty("java.home"));

    public static void main(String[] a) throws Exception {
        clean(W);
        sizes();
        missingModules();
        serviceModules();
        moduleApp();
        startup();
        jpackage();
    }

    // ── ① 크기 ─────────────────────────────────────────────
    static void sizes() throws Exception {
        System.out.println("① 런타임 크기");
        System.out.printf("   JDK 전체(%s) %s · lib/modules %s · jmods/ %s%n", JHOME.getFileName(), mb(du(JHOME)), mb(Files.size(JHOME.resolve("lib/modules"))), mb(du(JHOME.resolve("jmods"))));
        String[][] cases = {
                { "base", "java.base", "" },
                { "base-strip", "java.base", "--strip-debug --no-header-files --no-man-pages" },
                { "base-strip-zip9", "java.base", "--strip-debug --no-header-files --no-man-pages --compress=zip-9" },
                { "web", "java.base,java.sql,java.net.http,jdk.httpserver,java.logging", "--strip-debug --no-header-files --no-man-pages" },
                { "se", "java.se", "--strip-debug --no-header-files --no-man-pages" },
        };
        for (String[] c : cases) {
            List<String> args = new ArrayList<>(List.of("--add-modules", c[1], "--output", W.resolve("rt-" + c[0]).toString()));
            if (!c[2].isEmpty()) args.addAll(List.of(c[2].split(" ")));
            long t = System.nanoTime();
            tool(JLINK, args.toArray(String[]::new));
            long ms = (System.nanoTime() - t) / 1_000_000;
            Path rt = W.resolve("rt-" + c[0]);
            long mods = exec(List.of(rt.resolve("bin/java").toString(), "--list-modules")).lines().filter(l -> !l.isBlank()).count();
            System.out.printf("   %-16s 모듈 %2d개 · 전체 %8s · lib/modules %8s · jlink %4d ms  [%s %s]%n", c[0], mods, mb(du(rt)), mb(Files.size(rt.resolve("lib/modules"))), ms, c[1], c[2]);
        }
    }

    // ── ② 빠진 모듈 ───────────────────────────────────────
    static void missingModules() throws Exception {
        System.out.println("\n② 클래스 경로 앱을 java.base만 든 런타임에서");
        write("app/src/app/Report.java", """
                package app;
                public class Report {
                    public static void main(String[] a) throws Exception {
                        System.out.println("   시작 · 런타임 모듈 " + ModuleLayer.boot().modules().size() + "개");
                        java.sql.Timestamp ts = java.sql.Timestamp.valueOf("2026-10-29 09:00:00");
                        System.out.println("   java.sql.Timestamp → " + ts);
                        var log = java.util.logging.Logger.getLogger("app");
                        System.out.println("   java.util.logging → " + log.getName());
                    }
                }
                """);
        compile("-d", W.resolve("app/cls").toString(), W.resolve("app/src/app/Report.java").toString());
        tool(JAR, "--create", "--file", W.resolve("report.jar").toString(), "-C", W.resolve("app/cls").toString(), ".");
        run("rt-base/bin/java -cp report.jar app.Report", W.resolve("rt-base/bin/java").toString(), "-Dstdout.encoding=UTF-8", "-cp", "report.jar", "app.Report");
        String deps = tool(JDEPS, "--print-module-deps", "--ignore-missing-deps", W.resolve("report.jar").toString()).strip();
        System.out.println("   jdeps --print-module-deps report.jar → " + deps);
        tool(JLINK, "--add-modules", deps, "--strip-debug", "--no-header-files", "--no-man-pages", "--output", W.resolve("rt-report").toString());
        run("rt-report/bin/java -cp report.jar app.Report  (rt-report = " + mb(du(W.resolve("rt-report"))) + ")", W.resolve("rt-report/bin/java").toString(), "-Dstdout.encoding=UTF-8", "-cp", "report.jar", "app.Report");
    }

    // ── ③ 서비스로만 쓰이는 모듈 ────────────────────────────
    static void serviceModules() throws Exception {
        System.out.println("\n③ 한국어 날짜와 MS949(윈도 한글) — jdeps가 못 보는 의존성");
        write("kr/src/kr/Korean.java", """
                package kr;
                import java.nio.charset.Charset;
                import java.time.LocalDate;
                import java.time.format.DateTimeFormatter;
                import java.util.Locale;
                public class Korean {
                    public static void main(String[] a) {
                        String d = DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE a", Locale.KOREAN).format(LocalDate.of(2026, 10, 29).atTime(9, 0));
                        System.out.println("   날짜: " + d);
                        byte[] ms949 = { (byte) 0xC7, (byte) 0xD1, (byte) 0xB1, (byte) 0xDB };          // 윈도에서 저장한 "한글"
                        String text;
                        try { text = new String(ms949, Charset.forName("MS949")); } catch (Exception e) { text = e.getClass().getSimpleName() + ": " + e.getMessage(); }
                        System.out.println("   MS949 바이트 → " + text + " · EUC-KR 지원? " + Charset.isSupported("EUC-KR") + " · 문자 집합 " + Charset.availableCharsets().size() + "개 · 로캘 "
                                + java.util.Arrays.stream(Locale.getAvailableLocales()).count() + "개");
                    }
                }
                """);
        compile("-d", W.resolve("kr/cls").toString(), W.resolve("kr/src/kr/Korean.java").toString());
        System.out.println("   jdeps --print-module-deps → " + tool(JDEPS, "--print-module-deps", W.resolve("kr/cls").toString()).strip());
        run("JDK 전체", JHOME.resolve("bin/java").toString(), "-Dstdout.encoding=UTF-8", "-cp", "kr/cls", "kr.Korean");
        run("rt-base (java.base만)", W.resolve("rt-base/bin/java").toString(), "-Dstdout.encoding=UTF-8", "-cp", "kr/cls", "kr.Korean");
        tool(JLINK, "--add-modules", "java.base,jdk.localedata,jdk.charsets", "--include-locales", "ko,en", "--strip-debug", "--no-header-files", "--no-man-pages", "--output", W.resolve("rt-ko").toString());
        run("rt-ko (+jdk.localedata --include-locales ko,en +jdk.charsets) = " + mb(du(W.resolve("rt-ko"))), W.resolve("rt-ko/bin/java").toString(), "-Dstdout.encoding=UTF-8", "-cp", "kr/cls", "kr.Korean");
        System.out.println("   jlink --suggest-providers java.nio.charset.spi.CharsetProvider:");
        tool(JLINK, "--suggest-providers", "java.nio.charset.spi.CharsetProvider").lines().filter(l -> !l.isBlank()).limit(4).forEach(l -> System.out.println("     " + l.strip()));
    }

    // ── ④ 모듈 앱 + 런처 ───────────────────────────────────
    static void moduleApp() throws Exception {
        System.out.println("\n④ 모듈 앱을 런타임에 넣고 런처 만들기");
        write("mods/src/shop.app/module-info.java", "module shop.app { requires java.net.http; }");
        write("mods/src/shop.app/shop/app/Main.java", "package shop.app; public class Main { public static void main(String[] a) { System.out.println(\"   shop.app 실행 · 모듈 \" + Main.class.getModule().getName() + \" · java.home \" + System.getProperty(\"java.home\").replaceAll(\".*/\", \"\") + \" · 모듈 수 \" + ModuleLayer.boot().modules().size()); } }");
        compile("--module-source-path", W.resolve("mods/src").toString(), "-d", W.resolve("mods/out").toString(), "--module", "shop.app");
        tool(JLINK, "--module-path", W.resolve("mods/out").toString(), "--add-modules", "shop.app", "--launcher", "shop=shop.app/shop.app.Main", "--add-options=-Dstdout.encoding=UTF-8",
                "--strip-debug", "--no-header-files", "--no-man-pages", "--output", W.resolve("rt-shop").toString());
        System.out.println("   rt-shop/bin: " + Files.list(W.resolve("rt-shop/bin")).map(p -> p.getFileName().toString()).sorted().toList() + " · 크기 " + mb(du(W.resolve("rt-shop"))));
        System.out.println("   rt-shop/bin/shop 내용(일부): " + Files.readAllLines(W.resolve("rt-shop/bin/shop")).stream().filter(l -> l.contains("JLINK_VM_OPTIONS") || l.contains("-m ")).toList());
        run("rt-shop/bin/shop", W.resolve("rt-shop/bin/shop").toString());
        System.out.println("   rt-shop/release: " + Files.readAllLines(W.resolve("rt-shop/release")).stream().filter(l -> l.startsWith("MODULES") || l.startsWith("JAVA_VERSION")).toList());
        // 자동 모듈은 jlink에 못 넣음
        write("auto/src/com/acme/A.java", "package com.acme; public class A {}");
        compile("-d", W.resolve("auto/cls").toString(), W.resolve("auto/src/com/acme/A.java").toString());
        Files.createDirectories(W.resolve("automp"));
        tool(JAR, "--create", "--file", W.resolve("automp/acme-util-1.0.jar").toString(), "-C", W.resolve("auto/cls").toString(), ".");
        System.out.println("   자동 모듈(acme.util)을 jlink에 넣으면 → " + toolErr(JLINK, "--module-path", W.resolve("automp").toString(), "--add-modules", "acme.util", "--output", W.resolve("rt-auto").toString()).strip());
    }

    // ── ⑤ 시작 시간 ───────────────────────────────────────
    static void startup() throws Exception {
        System.out.println("\n⑤ 시작 시간 — Hello 한 줄, 7번 중 가운데 값");
        write("hello/Hello.java", "public class Hello { public static void main(String[] a) { System.out.println(\"hi\"); } }");
        compile("-d", W.resolve("hello/cls").toString(), W.resolve("hello/Hello.java").toString());
        String cdsLog = exec(List.of(JHOME.resolve("bin/jlink").toString(), "--add-modules", "java.base", "--strip-debug", "--no-header-files", "--no-man-pages", "--generate-cds-archive", "--output", W.resolve("rt-base-cds").toString()));
        System.out.println("   jlink --generate-cds-archive: 경고 " + cdsLog.lines().filter(l -> l.contains("[warning][cds]")).count() + "줄(예: " + cdsLog.lines().filter(l -> l.contains("Preload Warning")).findFirst().orElse("").replaceAll("^\\[[^]]*\\]", "").strip() + ") · 마지막 줄 \"" + cdsLog.lines().reduce((x, y) -> y).orElse("") + "\"");
        String[][] cases = { { "JDK 전체", JHOME.resolve("bin/java").toString(), "" }, { "JDK 전체 -Xshare:off", JHOME.resolve("bin/java").toString(), "-Xshare:off" },
                { "rt-base (CDS 없음)", W.resolve("rt-base-strip/bin/java").toString(), "" }, { "rt-base + --generate-cds-archive", W.resolve("rt-base-cds/bin/java").toString(), "" } };
        for (String[] c : cases) {
            List<Long> ts = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                List<String> cmd = new ArrayList<>(List.of(c[1]));
                if (!c[2].isEmpty()) cmd.add(c[2]);
                cmd.addAll(List.of("-cp", "hello/cls", "Hello"));
                long t = System.nanoTime();
                exec(cmd);
                ts.add((System.nanoTime() - t) / 1_000_000);
            }
            Collections.sort(ts);
            String share = exec(List.of(c[1], "-Xshare:auto", "-Xlog:cds=info", "-version")).lines().filter(l -> l.contains("Opened") || l.contains("Mapped") || l.contains("CDS archive")).findFirst().orElse("(CDS 기록 없음)");
            System.out.printf("   %-34s %4d ms (범위 %d~%d)%n", c[0], ts.get(3), ts.get(0), ts.get(6));
        }
        System.out.println("   lib/server/classes.jsa: JDK " + (Files.exists(JHOME.resolve("lib/server/classes.jsa")) ? mb(Files.size(JHOME.resolve("lib/server/classes.jsa"))) : "없음")
                + " · rt-base-strip " + (Files.exists(W.resolve("rt-base-strip/lib/server/classes.jsa")) ? "있음" : "없음")
                + " · rt-base-cds " + (Files.exists(W.resolve("rt-base-cds/lib/server/classes.jsa")) ? mb(Files.size(W.resolve("rt-base-cds/lib/server/classes.jsa"))) : "없음"));
    }

    // ── ⑥ jpackage ─────────────────────────────────────────
    static void jpackage() throws Exception {
        System.out.println("\n⑥ jpackage");
        Files.createDirectories(W.resolve("input"));
        Files.copy(W.resolve("report.jar"), W.resolve("input/report.jar"));
        long t = System.nanoTime();
        String out = tool(JPACKAGE, "--type", "app-image", "--name", "report", "--input", W.resolve("input").toString(), "--main-jar", "report.jar", "--main-class", "app.Report",
                "--runtime-image", W.resolve("rt-report").toString(), "--dest", W.resolve("pkg").toString(), "--java-options", "-Dstdout.encoding=UTF-8");
        System.out.println("   app-image " + (System.nanoTime() - t) / 1_000_000 + " ms " + out.strip());
        Path img = W.resolve("pkg/report");
        try (Stream<Path> s = Files.walk(img, 2)) { System.out.println("   pkg/report/ (2단계): " + s.filter(p -> !p.equals(img)).map(p -> img.relativize(p).toString()).sorted().toList()); }
        System.out.println("   크기 " + mb(du(img)) + " · lib/app/report.cfg: " + Files.readAllLines(img.resolve("lib/app/report.cfg")).stream().filter(l -> !l.isBlank()).toList());
        run("pkg/report/bin/report", img.resolve("bin/report").toString());
        System.out.println("   --type deb → " + toolErr(JPACKAGE, "--type", "deb", "--name", "report", "--input", W.resolve("input").toString(), "--main-jar", "report.jar",
                "--main-class", "app.Report", "--runtime-image", W.resolve("rt-report").toString(), "--dest", W.resolve("pkg-deb").toString()).lines().filter(l -> !l.isBlank()).limit(3).collect(Collectors.joining(" / ")));
        if (Files.exists(W.resolve("pkg-deb"))) try (Stream<Path> s = Files.list(W.resolve("pkg-deb"))) {
            for (Path p : s.toList()) {
                System.out.println("   만들어진 파일: " + p.getFileName() + " " + mb(Files.size(p)));
                exec(List.of("dpkg-deb", "--info", p.toString())).lines().filter(l -> l.contains("Package:") || l.contains("Installed-Size") || l.contains("Depends")).forEach(l -> System.out.println("     " + l.strip()));
                exec(List.of("dpkg-deb", "--contents", p.toString())).lines().limit(4).forEach(l -> System.out.println("     " + l.replaceAll("\\s+", " ")));
            }
        }
    }

    // ── 도우미 ─────────────────────────────────────────────
    static String mb(long b) { return String.format("%.1f MB", b / 1048576.0); }
    static long du(Path p) throws IOException { try (Stream<Path> s = Files.walk(p)) { return s.filter(Files::isRegularFile).mapToLong(f -> f.toFile().length()).sum(); } }
    static void write(String rel, String c) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, c); }
    static void compile(String... args) { StringWriter o = new StringWriter(); if (JAVAC.run(new PrintWriter(o), new PrintWriter(o), args) != 0) throw new IllegalStateException(o.toString()); }
    static String tool(ToolProvider t, String... args) {
        StringWriter o = new StringWriter();
        int rc = t.run(new PrintWriter(o), new PrintWriter(o), args);
        if (rc != 0) throw new IllegalStateException(t.name() + " 실패: " + o);
        return o.toString();
    }
    static String toolErr(ToolProvider t, String... args) {
        StringWriter o = new StringWriter();
        int rc = t.run(new PrintWriter(o), new PrintWriter(o), args);
        return "종료 코드 " + rc + " · " + o.toString().replace(W.toString(), "work");
    }
    static void run(String label, String... cmd) throws Exception {
        System.out.println("   $ " + label);
        exec(List.of(cmd)).lines().filter(l -> !l.strip().startsWith("at ") && !l.strip().startsWith("...")).limit(6).forEach(l -> System.out.println("  " + l));
    }
    static String exec(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).map(l -> l.replace(W.toString(), "work")).collect(Collectors.joining("\n"));
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
