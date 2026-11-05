import api.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 19-09 ServiceLoader와 SPI
 *   ① 기본: META-INF/services 파일 · 순서 · 게으른 생성   ② stream()과 Provider.type() — 만들기 전에 고르기
 *   ③ 캐시와 reload   ④ 어느 로더로 찾나 (스레드 컨텍스트 로더)   ⑤ 새 로더로 플러그인 추가
 *   ⑥ 잘못된 설정 파일   ⑦ JDBC: Class.forName 없이 드라이버 찾기 + 로더 함정 (자식 JVM)
 *   ⑧ 모듈: provides/uses, provider() (자식 JVM)   ⑨ JDK 안의 SPI
 *   javac -d out -sourcepath src SpiLab.java && java -Dstdout.encoding=UTF-8 -cp out SpiLab
 */
public class SpiLab {
    static final Path OUT = Path.of("out");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("jdbc")) { jdbc(); return; }
        build();
        basic();
        streamAndType();
        cacheAndReload();
        whichLoader();
        hotPlug();
        badConfig();
        System.out.println("\n⑦ JDBC — 새 JVM에서 DriverManager 첫 사용");
        child(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-cp", OUT + File.pathSeparator + OUT.resolve("fake"), "SpiLab", "jdbc"));
        modules();
        jdkSpis();
    }

    // ── 준비: 공급자들을 따로따로 컴파일 (javac도 ServiceLoader로 찾은 ToolProvider) ──
    static void build() throws IOException {
        ToolProvider javac = ToolProvider.findFirst("javac").orElseThrow();
        for (String m : List.of("ko", "en", "fr", "bad", "fake", "fake2")) {
            Path src = Path.of("src", m), dst = OUT.resolve(m);
            List<String> args = new ArrayList<>(List.of("-d", dst.toString(), "-cp", OUT.toString(), "-encoding", "UTF-8"));
            try (Stream<Path> s = Files.walk(src)) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> args.add(p.toString())); }
            int rc = javac.run(System.out, System.err, args.toArray(String[]::new));
            if (rc != 0) throw new IllegalStateException("javac " + m + " 실패");
            Path svc = src.resolve("META-INF/services");
            if (Files.isDirectory(svc)) try (Stream<Path> s = Files.list(svc)) {
                for (Path f : s.toList()) { Path t = dst.resolve("META-INF/services").resolve(f.getFileName()); Files.createDirectories(t.getParent()); Files.copy(f, t, StandardCopyOption.REPLACE_EXISTING); }
            }
        }
        System.out.println("준비: ko·en·fr·bad·fake·fake2를 각각 out/<이름>/ 에 컴파일 (javac = " + javac.getClass().getName() + ")");
    }
    static URLClassLoader loader(String... dirs) throws MalformedURLException {
        URL[] urls = new URL[dirs.length];
        for (int i = 0; i < dirs.length; i++) urls[i] = OUT.resolve(dirs[i]).toUri().toURL();
        return new URLClassLoader("plugins" + Arrays.toString(dirs), urls, SpiLab.class.getClassLoader());
    }

    // ── ① 기본 ─────────────────────────────────────────────
    static void basic() throws Exception {
        System.out.println("\n① 기본 — out/ko/META-INF/services/api.Greeter = \"" + Files.readString(OUT.resolve("ko/META-INF/services/api.Greeter")).replace("\n", "⏎") + "\"");
        for (String[] order : new String[][] { { "ko", "en" }, { "en", "ko" } }) {
            ServiceLoader<Greeter> sl = ServiceLoader.load(Greeter.class, loader(order));
            System.out.println("   경로 " + Arrays.toString(order) + " · load() 직후 — 아직 아무것도 안 만듦");
            for (Greeter g : sl) System.out.println("     → " + g.getClass().getName() + ": " + g.greet("민수"));
        }
    }

    // ── ② stream과 type ────────────────────────────────────
    static void streamAndType() throws Exception {
        System.out.println("\n② stream() — 클래스만 보고 고른 뒤 그것만 만들기");
        ServiceLoader<Greeter> sl = ServiceLoader.load(Greeter.class, loader("ko", "en"));
        List<String> types = sl.stream().map(p -> p.type().getSimpleName() + "@" + p.type().getAnnotation(Lang.class).value()).toList();
        System.out.println("   종류 " + types + "   ← 객체 생성 없음");
        Greeter en = sl.stream().filter(p -> p.type().getAnnotation(Lang.class).value().equals("en")).findFirst().orElseThrow().get();
        System.out.println("   en만 get() → " + en.greet("민수"));
    }

    // ── ③ 캐시와 reload ────────────────────────────────────
    static void cacheAndReload() throws Exception {
        System.out.println("\n③ 캐시와 reload");
        ServiceLoader<Greeter> sl = ServiceLoader.load(Greeter.class, loader("ko"));
        System.out.println("   첫 순회:");
        Greeter first = sl.iterator().next();
        System.out.println("   두 번째 순회:");
        Greeter second = sl.iterator().next();
        System.out.println("   같은 객체? " + (first == second));
        sl.reload();
        System.out.println("   reload() 뒤 순회:");
        Greeter third = sl.iterator().next();
        System.out.println("   같은 객체? " + (first == third));
        System.out.println("   새 ServiceLoader로 findFirst():");
        System.out.println("   같은 객체? " + (first == ServiceLoader.load(Greeter.class, loader("ko")).findFirst().orElseThrow()));
    }

    // ── ④ 어느 로더로 찾나 ─────────────────────────────────
    static void whichLoader() throws Exception {
        System.out.println("\n④ 어느 로더로 찾나 — load(Greeter.class)는 스레드 컨텍스트 로더를 써요");
        URLClassLoader plugins = loader("ko", "en");
        System.out.println("   컨텍스트 로더 = " + Thread.currentThread().getContextClassLoader().getName() + " → 공급자 " + count(ServiceLoader.load(Greeter.class)) + "개");
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(plugins);
        try { System.out.println("   컨텍스트 로더 = " + plugins.getName() + " → 공급자 " + count(ServiceLoader.load(Greeter.class)) + "개"); }
        finally { Thread.currentThread().setContextClassLoader(old); }
        System.out.println("   load(Greeter.class, plugins) → 공급자 " + count(ServiceLoader.load(Greeter.class, plugins)) + "개 · loadInstalled → " + count(ServiceLoader.loadInstalled(Greeter.class)) + "개");
    }
    static long count(ServiceLoader<?> sl) { return sl.stream().count(); }

    // ── ⑤ 새 로더로 플러그인 추가 ───────────────────────────
    static void hotPlug() throws Exception {
        System.out.println("\n⑤ 플러그인 추가 — 실행 중에 fr을 넣은 새 로더로");
        System.out.println("   [ko, en]     → " + ServiceLoader.load(Greeter.class, loader("ko", "en")).stream().map(p -> p.type().getSimpleName()).toList());
        System.out.println("   [ko, en, fr] → " + ServiceLoader.load(Greeter.class, loader("ko", "en", "fr")).stream().map(p -> p.type().getSimpleName()).toList());
    }

    // ── ⑥ 잘못된 설정 ─────────────────────────────────────
    static void badConfig() throws Exception {
        System.out.println("\n⑥ 잘못된 설정 — out/bad/META-INF/services/api.Greeter = " + Files.readAllLines(OUT.resolve("bad/META-INF/services/api.Greeter")));
        Iterator<Greeter> it = ServiceLoader.load(Greeter.class, loader("bad", "ko")).iterator();
        for (int step = 1; step <= 6; step++) {
            try {
                if (!it.hasNext()) { System.out.println("   " + step + ". 끝"); break; }
                Greeter g = it.next();
                System.out.println("   " + step + ". 성공 " + g.getClass().getName());
            } catch (ServiceConfigurationError e) {
                System.out.println("   " + step + ". ServiceConfigurationError: " + e.getMessage() + (e.getCause() != null ? " ← " + e.getCause().getClass().getSimpleName() : ""));
            }
        }
    }

    // ── ⑦ JDBC (자식 JVM에서) ──────────────────────────────
    static void jdbc() throws Exception {
        System.out.println("   main 시작 — 아직 DriverManager를 안 씀 (Class.forName 없음)");
        Connection c = DriverManager.getConnection("jdbc:fake:orders");
        System.out.println("   getConnection → " + c + " · isValid " + c.isValid(1));
        System.out.println("   drivers() → " + DriverManager.drivers().map(d -> d.getClass().getName()).toList());
        try { DriverManager.getConnection("jdbc:nothing:x"); }
        catch (SQLException e) { System.out.println("   jdbc:nothing → " + e.getMessage()); }
        URLClassLoader child = loader("fake2");
        Class.forName("fake2.FakeDriver2", true, child);              // 자식 로더에서 드라이버를 올려 등록
        try { DriverManager.getConnection("jdbc:fake2:x"); }
        catch (SQLException e) { System.out.println("   jdbc:fake2 (자식 로더의 드라이버) → " + e.getMessage()); }
        System.out.println("   drivers() → " + DriverManager.drivers().map(d -> d.getClass().getName()).toList() + "   ← FakeDriver2는 호출자 로더에서 안 보여 빠짐");
    }

    // ── ⑧ 모듈 ─────────────────────────────────────────────
    static void modules() throws Exception {
        System.out.println("\n⑧ 모듈 — provides … with / uses");
        ToolProvider javac = ToolProvider.findFirst("javac").orElseThrow();
        List<String> args = new ArrayList<>(List.of("-d", OUT.resolve("mods").toString(), "--module-source-path", "mods", "-encoding", "UTF-8"));
        try (Stream<Path> s = Files.walk(Path.of("mods"))) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> args.add(p.toString())); }
        if (javac.run(System.out, System.err, args.toArray(String[]::new)) != 0) throw new IllegalStateException("모듈 컴파일 실패");
        System.out.println("   [app — uses api.Greeter]");
        child(List.of(JAVA, "-Dstdout.encoding=UTF-8", "--module-path", OUT.resolve("mods").toString(), "--add-modules", "greet.ko,greet.en", "-m", "app/app.Main"));
        System.out.println("   [app — --add-modules 없이: 서비스 바인딩이 공급자 모듈을 알아서 넣음]");
        child(List.of(JAVA, "-Dstdout.encoding=UTF-8", "--module-path", OUT.resolve("mods").toString(), "-m", "app/app.Main"));
        System.out.println("   [forgot — uses 선언 없음]");
        child(List.of(JAVA, "-Dstdout.encoding=UTF-8", "--module-path", OUT.resolve("mods").toString(), "--add-modules", "greet.ko", "-m", "forgot/forgot.Main"));
    }

    // ── ⑨ JDK 안의 SPI ─────────────────────────────────────
    static void jdkSpis() {
        System.out.println("\n⑨ JDK 안의 SPI");
        System.out.println("   ToolProvider: " + ServiceLoader.load(ToolProvider.class).stream().map(p -> p.get().name()).sorted().toList());
        System.out.println("   FileSystemProvider: " + java.nio.file.spi.FileSystemProvider.installedProviders().stream().map(java.nio.file.spi.FileSystemProvider::getScheme).toList());
        System.out.println("   Processor(어노테이션 프로세서, 19-04) on 클래스 경로: " + count(ServiceLoader.load(javax.annotation.processing.Processor.class)) + "개");
        System.out.println("   Charset 수 " + java.nio.charset.Charset.availableCharsets().size() + " · System.LoggerFinder " + System.LoggerFinder.getLoggerFinder().getClass().getName());
    }

    static void child(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) if (!line.startsWith("Picked up")) System.out.println(line);
        }
        p.waitFor();
    }
}
