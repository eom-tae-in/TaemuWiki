import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * 20-10 컨테이너로 배포하기 — 컨테이너 엔진 없이, 이미지가 하는 일을 손으로
 *   ① 이미지 레이어: fat jar 한 층 vs 런타임·의존성·앱 층 — 코드 한 줄 바꾸면 무엇이 바뀌나 (tar → sha256)
 *   ② 레이어와 파일 시각: 같은 내용인데 digest가 바뀌는 경우
 *   ③ 런타임 크기: 전체 JDK vs jlink 런타임
 *   ④ PID 1과 SIGTERM: exec 형식 / 셸 형식 / exec 쓴 스크립트 (unshare로 PID 네임스페이스)
 *   java -Dstdout.encoding=UTF-8 ContainerLab.java       (리눅스, root, unshare·tar·gzip 필요)
 */
public class ContainerLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final Path MAVEN_LIB = Path.of(System.getProperty("deps", "/opt/maven/lib"));     // "의존성" 대용: 설치된 Maven의 jar들
    static final String BIN = Path.of(System.getProperty("java.home"), "bin").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        layers();
        mtimes();
        runtimeSize();
        signals();
    }

    // ── ① 레이어 ──────────────────────────────────────────
    record Layer(String name, long tarBytes, long gzBytes, String digest) {}
    static void layers() throws Exception {
        List<Path> jars = files(MAVEN_LIB).stream().filter(p -> p.toString().endsWith(".jar")).toList();
        System.out.println("① 이미지 레이어 — 앱(주문 서비스) + 의존성 jar " + jars.size() + "개");
        Path lib = W.resolve("img/lib");
        Files.createDirectories(lib);
        for (Path j : jars) Files.copy(j, lib.resolve(j.getFileName()));
        Path guava = files(lib).stream().filter(p -> p.getFileName().toString().startsWith("guava-")).findFirst().orElseThrow();
        Map<String, List<Layer>> result = new LinkedHashMap<>();
        for (String ver : List.of("v1", "v2")) {
            write("src/app/Main.java", "package app;\nimport com.google.common.base.Strings;\npublic class Main {\n    public static void main(String[] a) {\n"
                    + "        System.out.println(Strings.repeat(\"=\", 8) + \" 주문 서비스 " + ver + "\");\n    }\n}\n");
            delete(W.resolve("classes"));
            run(W, BIN + "/javac", "-cp", guava.toString(), "-d", "classes", "src/app/Main.java");
            Files.deleteIfExists(W.resolve("img/app.jar"));
            run(W, BIN + "/jar", "--create", "--date=2026-01-01T00:00:00Z", "--file", "img/app.jar", "--main-class", "app.Main", "-C", "classes", ".");
            if (ver.equals("v1")) System.out.println("   실행 확인: " + run(W, BIN + "/java", "-Dstdout.encoding=UTF-8", "-cp", "img/app.jar:img/lib/*", "app.Main").strip());
            // fat jar: 의존성을 모두 풀어 앱과 한 jar로
            Path fat = W.resolve("fat");
            delete(fat);
            Files.createDirectories(fat);
            for (Path j : files(lib)) run(fat, "unzip", "-qo", j.toString(), "-x", "META-INF/*");
            run(fat, "cp", "-r", W.resolve("classes/app").toString(), ".");
            Files.createDirectories(W.resolve("img-fat"));
            Files.deleteIfExists(W.resolve("img-fat/app-all.jar"));
            run(W, BIN + "/jar", "--create", "--date=2026-01-01T00:00:00Z", "--file", "img-fat/app-all.jar", "--main-class", "app.Main", "-C", "fat", ".");
            List<Layer> ls = new ArrayList<>();
            ls.add(layer("fat: app-all.jar", W.resolve("img-fat"), "app-all.jar"));
            ls.add(layer("층: lib/ (의존성)", W.resolve("img"), "lib"));
            ls.add(layer("층: app.jar", W.resolve("img"), "app.jar"));
            result.put(ver, ls);
        }
        System.out.println("   레이어(결정적 tar)            v1 digest      v2 digest      바뀜   압축 크기");
        for (int i = 0; i < 3; i++) {
            Layer x = result.get("v1").get(i), y = result.get("v2").get(i);
            System.out.printf("   %-26s %s   %s   %-4s   %,d B (tar %,d B)%n", x.name, x.digest, y.digest, x.digest.equals(y.digest) ? "같음" : "다름", y.gzBytes, y.tarBytes);
        }
        long fatPush = result.get("v2").get(0).gzBytes, layeredPush = result.get("v2").get(2).gzBytes;
        System.out.printf("   v2 배포 때 새로 올릴 바이트: fat %,d B  vs  층 나눔 %,d B%n", fatPush, layeredPush);
    }

    // ── ② 파일 시각 ───────────────────────────────────────
    static void mtimes() throws Exception {
        System.out.println("\n② 같은 내용, 다른 시각 — lib/의 jar들을 다시 복사(시각만 바뀜)");
        Path lib = W.resolve("img/lib");
        String plain1 = sha(tar(W.resolve("img"), "lib", false)), det1 = sha(tar(W.resolve("img"), "lib", true));
        Thread.sleep(1100);
        for (Path j : files(lib)) Files.setLastModifiedTime(j, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis()));
        String plain2 = sha(tar(W.resolve("img"), "lib", false)), det2 = sha(tar(W.resolve("img"), "lib", true));
        System.out.printf("   tar 기본(시각 포함)        %s → %s  %s%n", plain1, plain2, plain1.equals(plain2) ? "같음" : "다름");
        System.out.printf("   tar 시각 고정(--mtime=@1)  %s → %s  %s%n", det1, det2, det1.equals(det2) ? "같음" : "다름");
    }

    // ── ③ 런타임 크기 ─────────────────────────────────────
    static void runtimeSize() throws Exception {
        System.out.println("\n③ 런타임 층의 크기");
        Path guava = files(W.resolve("img/lib")).stream().filter(p -> p.getFileName().toString().startsWith("guava-")).findFirst().orElseThrow();
        String mods = run(W, BIN + "/jdeps", "--print-module-deps", "--ignore-missing-deps", "--multi-release", "25", "--class-path", guava.toString(), "img/app.jar")
                .lines().filter(l -> !l.isBlank()).reduce((x, y) -> y).orElse("java.base").strip();
        System.out.println("   jdeps가 뽑은 모듈: " + mods);
        run(W, BIN + "/jlink", "--add-modules", mods, "--strip-debug", "--no-man-pages", "--no-header-files", "--compress=zip-6", "--output", "rt");
        String ok = run(W, W.resolve("rt/bin/java").toString(), "-Dstdout.encoding=UTF-8", "-cp", "img/app.jar:img/lib/*", "app.Main").strip();
        System.out.printf("   전체 JDK(%s)  %,d MB%n", System.getProperty("java.home"), du(Path.of(System.getProperty("java.home"))) / 1_000_000);
        Layer rt = layer("rt", W, "rt");
        System.out.printf("   jlink 런타임 rt/     %,d MB (압축 층 %,d MB) → 실행: %s%n", du(W.resolve("rt")) / 1_000_000, rt.gzBytes / 1_000_000, ok);
    }

    // ── ④ PID 1과 SIGTERM ─────────────────────────────────
    static void signals() throws Exception {
        System.out.println("\n④ PID 1과 SIGTERM — unshare --pid --fork로 새 PID 네임스페이스(컨테이너처럼)");
        write("svc/Svc.java", """
                public class Svc {
                    public static void main(String[] a) throws Exception {
                        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                            System.out.println("훅: 하던 요청 마무리·연결 닫기");
                            try { Thread.sleep(300); } catch (InterruptedException e) { }
                            System.out.println("훅: 정리 끝");
                        }));
                        System.out.println("준비 (내 PID = " + ProcessHandle.current().pid() + ")");
                        Thread.sleep(60_000);
                    }
                }
                """);
        run(W, BIN + "/javac", "-d", "svc", "svc/Svc.java");
        String java = BIN + "/java -Dstdout.encoding=UTF-8 -cp svc Svc";
        scenario("exec 형식 ENTRYPOINT [\"java\", ...]", List.of(BIN + "/java", "-Dstdout.encoding=UTF-8", "-cp", "svc", "Svc"));
        scenario("셸 형식 / exec 없는 스크립트: sh -c \"…; java …\"", List.of("sh", "-c", "echo setup-done; " + java));
        scenario("스크립트 + exec: sh -c \"…; exec java …\"", List.of("sh", "-c", "echo setup-done; exec " + java));
        scenario("java -Xrs가 PID 1", List.of(BIN + "/java", "-Xrs", "-Dstdout.encoding=UTF-8", "-cp", "svc", "Svc"));
    }
    static void scenario(String title, List<String> inner) throws Exception {
        System.out.println("   ▶ " + title);
        List<String> cmd = new ArrayList<>(List.of("unshare", "--pid", "--fork", "--mount-proc"));
        cmd.addAll(inner);
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        long t0 = System.nanoTime();
        List<String> lines = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch ready = new CountDownLatch(1);
        Thread reader = Thread.ofPlatform().start(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                for (String l; (l = r.readLine()) != null; ) {
                    if (l.startsWith("Picked up") || l.startsWith("unshare:")) continue;   // unshare 자신의 메시지는 빼고
                    lines.add(String.format("%5d ms  %s", (System.nanoTime() - t0) / 1_000_000, l));
                    if (l.startsWith("준비")) ready.countDown();
                }
            } catch (IOException e) { }
        });
        if (!ready.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("준비 안 됨: " + lines);
        ProcessHandle init = p.toHandle().children().findFirst().orElseThrow();                 // 네임스페이스의 PID 1
        String tree = init.info().command().map(c -> Path.of(c).getFileName().toString()).orElse("?") + " → "
                + init.descendants().map(h -> h.info().command().map(c -> Path.of(c).getFileName().toString()).orElse("?")).toList();
        lines.add(String.format("%5d ms  (밖에서 본 PID 1: %s, kill -TERM)", (System.nanoTime() - t0) / 1_000_000, tree));
        exec("kill", "-TERM", String.valueOf(init.pid()));
        boolean killed = false;
        if (!p.waitFor(3, TimeUnit.SECONDS)) {
            killed = true;
            boolean javaAlive = init.descendants().anyMatch(h -> h.info().command().orElse("").endsWith("java")) || init.info().command().orElse("").endsWith("java");
            lines.add(String.format("%5d ms  (3초 지나도 안 끝남, java 살아 있음=%s → 유예 시간이 끝났다 치고 kill -KILL)", (System.nanoTime() - t0) / 1_000_000, javaAlive));
            exec("kill", "-KILL", String.valueOf(init.pid()));
            p.waitFor(5, TimeUnit.SECONDS);
        }
        reader.join(2000);
        lines.add(String.format("%5d ms  (끝, %s)", (System.nanoTime() - t0) / 1_000_000, killed ? "SIGKILL로 강제 종료 — 컨테이너라면 종료 코드 137" : "종료 코드 " + p.exitValue()));
        lines.forEach(l -> System.out.println("     " + l));
    }

    // ── 도우미 ─────────────────────────────────────────────
    static Layer layer(String name, Path dir, String entry) throws Exception {
        Path t = tar(dir, entry, true);
        byte[] gz = gzip(t);
        return new Layer(name, Files.size(t), gz.length, sha(t));
    }
    static Path tar(Path dir, String entry, boolean deterministic) throws Exception {
        Path out = Files.createTempFile(W, "layer", ".tar");
        List<String> cmd = new ArrayList<>(List.of("tar", "--format=gnu", "--sort=name", "-cf", out.toString(), "-C", dir.toString()));
        if (deterministic) cmd.addAll(2, List.of("--mtime=@1", "--owner=0", "--group=0", "--numeric-owner"));
        cmd.add(entry);
        exec(cmd.toArray(String[]::new));
        return out;
    }
    static byte[] gzip(Path f) throws Exception {
        Process p = new ProcessBuilder("gzip", "-n", "-6", "-c", f.toString()).start();
        byte[] b = p.getInputStream().readAllBytes();
        p.waitFor();
        return b;
    }
    static String sha(Path f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(f)) { in.transferTo(new java.security.DigestOutputStream(OutputStream.nullOutputStream(), md)); }
        return HexFormat.of().formatHex(md.digest()).substring(0, 12);
    }
    static long du(Path d) throws IOException {
        try (Stream<Path> s = Files.walk(d)) { return s.filter(Files::isRegularFile).mapToLong(p -> p.toFile().length()).sum(); }
    }
    static List<Path> files(Path d) throws IOException { try (Stream<Path> s = Files.list(d)) { return s.filter(Files::isRegularFile).sorted().toList(); } }
    static String run(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IllegalStateException(String.join(" ", cmd) + "\n" + out);
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static void exec(String... cmd) throws Exception { run(W, cmd); }
    static void write(String rel, String c) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, c); }
    static void delete(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
    static void clean(Path d) throws IOException { delete(d); Files.createDirectories(d); }
}
