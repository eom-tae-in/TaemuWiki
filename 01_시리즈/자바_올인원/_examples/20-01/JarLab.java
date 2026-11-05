import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.jar.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;
import java.util.zip.*;

/**
 * 20-01 JAR 해부
 *   ① JAR = ZIP + META-INF/MANIFEST.MF   ② 실행 가능 JAR과 -cp 무시, Class-Path   ③ 매니페스트 함정(마지막 줄, 72바이트)
 *   ④ Add-Opens (실행 가능 JAR에서만)   ⑤ Fat JAR과 중첩 JAR   ⑥ 서명과 변조   ⑦ 재현 가능한 빌드(--date)
 *   java -Dstdout.encoding=UTF-8 JarLab.java      (소스 파일 모드로 바로 실행)
 */
public class JarLab {
    static final Path W = Path.of("work");
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow(), JAR = ToolProvider.findFirst("jar").orElseThrow();
    static final String BIN = Path.of(System.getProperty("java.home"), "bin").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        Files.createDirectories(W);
        tool(JAVAC, "-d", W.resolve("classes").toString(), "-encoding", "UTF-8",
                "src/app/Main.java", "src/lib/Greeting.java", "src/peek/Peek.java");
        anatomy();
        executable();
        manifestTraps();
        addOpens();
        fatAndNested();
        signing();
        reproducible();
    }

    // ── ① 해부 ─────────────────────────────────────────────
    static void anatomy() throws Exception {
        System.out.println("① JAR = ZIP — jar --create --file app.jar --main-class app.Main");
        Path c = W.resolve("classes");
        tool(JAR, "--create", "--file", W.resolve("lib.jar").toString(), "-C", c.toString(), "lib");
        tool(JAR, "--create", "--file", W.resolve("app.jar").toString(), "--main-class", "app.Main", "-C", c.toString(), "app");
        byte[] head = Arrays.copyOf(Files.readAllBytes(W.resolve("app.jar")), 4);
        System.out.printf("   첫 4바이트 %02X %02X %02X %02X = \"PK\\3\\4\" (ZIP 로컬 파일 헤더) · 크기 %d바이트%n", head[0], head[1], head[2], head[3], Files.size(W.resolve("app.jar")));
        try (ZipFile z = new ZipFile(W.resolve("app.jar").toFile())) {
            for (ZipEntry e : Collections.list(z.entries()))
                System.out.printf("   %-26s %-8s 원래 %4d → 압축 %4d%n", e.getName(), e.getMethod() == ZipEntry.STORED ? "STORED" : "DEFLATED", e.getSize(), e.getCompressedSize());
            System.out.println("   MANIFEST.MF ↓");
            new String(z.getInputStream(z.getEntry("META-INF/MANIFEST.MF")).readAllBytes(), StandardCharsets.UTF_8).lines().forEach(l -> System.out.println("     | " + l));
        }
    }

    // ── ② 실행 가능 JAR ───────────────────────────────────
    static void executable() throws Exception {
        System.out.println("\n② 실행 가능 JAR — Main-Class와 클래스 경로");
        run("java -cp app.jar:lib.jar app.Main", BIN + "/java", "-Dstdout.encoding=UTF-8", "-cp", "app.jar" + File.pathSeparator + "lib.jar", "app.Main");
        run("java -jar app.jar", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "app.jar");
        run("java -cp lib.jar -jar app.jar   (← -cp는 무시돼요)", BIN + "/java", "-Dstdout.encoding=UTF-8", "-cp", "lib.jar", "-jar", "app.jar");
        Files.createDirectories(W.resolve("libs"));
        Files.copy(W.resolve("lib.jar"), W.resolve("libs/lib.jar"), StandardCopyOption.REPLACE_EXISTING);
        writeManifest("cp.mf", "Manifest-Version: 1.0\nMain-Class: app.Main\nClass-Path: libs/lib.jar\n");
        tool(JAR, "--create", "--file", W.resolve("app-cp.jar").toString(), "--manifest", W.resolve("cp.mf").toString(), "-C", W.resolve("classes").toString(), "app");
        run("java -jar app-cp.jar   (Class-Path: libs/lib.jar)", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "app-cp.jar");
        Path elsewhere = W.resolve("elsewhere");
        Files.createDirectories(elsewhere);
        Files.copy(W.resolve("app-cp.jar"), elsewhere.resolve("app-cp.jar"), StandardCopyOption.REPLACE_EXISTING);
        run("JAR만 다른 폴더로 옮겨 java -jar elsewhere/app-cp.jar", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "elsewhere/app-cp.jar");
    }

    // ── ③ 매니페스트 함정 ─────────────────────────────────
    static void manifestTraps() throws Exception {
        System.out.println("\n③ 매니페스트 함정");
        writeManifest("nonl.mf", "Manifest-Version: 1.0\nMain-Class: app.Main");          // 마지막 줄에 줄바꿈 없음
        tool(JAR, "--create", "--file", W.resolve("app-nonl.jar").toString(), "--manifest", W.resolve("nonl.mf").toString(), "-C", W.resolve("classes").toString(), "app", "-C", W.resolve("classes").toString(), "lib");
        run("마지막 줄에 줄바꿈 없는 매니페스트로 만든 JAR", BIN + "/java", "-jar", "app-nonl.jar");
        StringBuilder cp = new StringBuilder();
        for (int i = 1; i <= 6; i++) cp.append("libs/dependency-number-").append(i).append(".jar ");
        Manifest m = new Manifest();
        m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        m.getMainAttributes().put(Attributes.Name.CLASS_PATH, cp.toString().trim());
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        m.write(bo);
        System.out.println("   긴 Class-Path를 Manifest.write로 쓰면 — 한 줄 72바이트에서 접히고, 이어지는 줄은 공백 하나로 시작:");
        bo.toString(StandardCharsets.UTF_8).lines().forEach(l -> System.out.printf("     |%s| (%d바이트)%n", l, l.getBytes(StandardCharsets.UTF_8).length));
    }

    // ── ④ Add-Opens ───────────────────────────────────────
    static void addOpens() throws Exception {
        System.out.println("\n④ 매니페스트의 Add-Opens — 실행 가능 JAR로 띄울 때만");
        writeManifest("peek.mf", "Manifest-Version: 1.0\nMain-Class: peek.Peek\nAdd-Opens: java.base/java.lang\n");
        tool(JAR, "--create", "--file", W.resolve("peek.jar").toString(), "--manifest", W.resolve("peek.mf").toString(), "-C", W.resolve("classes").toString(), "peek");
        run("java -cp peek.jar peek.Peek", BIN + "/java", "-Dstdout.encoding=UTF-8", "-cp", "peek.jar", "peek.Peek");
        run("java -jar peek.jar", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "peek.jar");
    }

    // ── ⑤ Fat JAR과 중첩 JAR ──────────────────────────────
    static void fatAndNested() throws Exception {
        System.out.println("\n⑤ Fat JAR과 중첩 JAR");
        tool(JAR, "--create", "--file", W.resolve("fat.jar").toString(), "--main-class", "app.Main", "-C", W.resolve("classes").toString(), "app", "-C", W.resolve("classes").toString(), "lib");
        run("fat.jar (lib 클래스를 풀어서 함께 넣음)", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "fat.jar");
        Path nestDir = W.resolve("nest");
        Files.createDirectories(nestDir.resolve("BOOT-INF/lib"));
        Files.copy(W.resolve("lib.jar"), nestDir.resolve("BOOT-INF/lib/lib.jar"), StandardCopyOption.REPLACE_EXISTING);
        writeManifest("nested.mf", "Manifest-Version: 1.0\nMain-Class: app.Main\nClass-Path: BOOT-INF/lib/lib.jar\n");
        tool(JAR, "--create", "--file", W.resolve("nested.jar").toString(), "--manifest", W.resolve("nested.mf").toString(), "-C", W.resolve("classes").toString(), "app", "-C", nestDir.toString(), "BOOT-INF");
        try (ZipFile z = new ZipFile(W.resolve("nested.jar").toFile())) {
            System.out.println("   nested.jar 안: " + Collections.list(z.entries()).stream().map(ZipEntry::getName).filter(n -> !n.endsWith("/")).toList());
        }
        run("nested.jar (lib.jar을 통째로 안에 넣고 Class-Path로 가리킴)", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "nested.jar");
        // 중첩 JAR을 읽는 아주 작은 로더 — 스프링 부트 로더의 원리
        System.out.println("   [중첩 JAR 로더 30줄로 실행]");
        try (JarFile outer = new JarFile(W.resolve("nested.jar").toFile())) {
            Map<String, byte[]> classes = new HashMap<>();
            for (JarEntry e : Collections.list(outer.entries())) {
                if (e.getName().endsWith(".class")) classes.put(e.getName(), outer.getInputStream(e).readAllBytes());
                if (e.getName().startsWith("BOOT-INF/lib/") && e.getName().endsWith(".jar"))
                    try (JarInputStream in = new JarInputStream(outer.getInputStream(e))) {
                        for (JarEntry ie; (ie = in.getNextJarEntry()) != null; ) if (ie.getName().endsWith(".class")) classes.put(ie.getName(), in.readAllBytes());
                    }
            }
            ClassLoader nested = new ClassLoader("nested-loader", JarLab.class.getClassLoader().getParent()) {
                @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                    byte[] b = classes.get(name.replace('.', '/') + ".class");
                    if (b == null) throw new ClassNotFoundException(name);
                    return defineClass(name, b, 0, b.length);
                }
            };
            Class<?> main = nested.loadClass("app.Main");
            PrintStream old = System.out;
            ByteArrayOutputStream cap = new ByteArrayOutputStream();
            System.setOut(new PrintStream(cap, true, StandardCharsets.UTF_8));
            try { main.getMethod("main", String[].class).invoke(null, (Object) new String[0]); } finally { System.setOut(old); }
            cap.toString(StandardCharsets.UTF_8).lines().forEach(l -> System.out.println("     " + l));
            System.out.println("     중첩 JAR에서 꺼낸 클래스 " + classes.size() + "개: " + classes.keySet().stream().sorted().toList());
        }
    }

    // ── ⑥ 서명 ─────────────────────────────────────────────
    static void signing() throws Exception {
        System.out.println("\n⑥ 서명과 변조");
        String ks = "demo.p12";                                         // exec는 work/ 안에서 실행 → 이름만
        exec(BIN + "/keytool", "-genkeypair", "-keystore", ks, "-storepass", "changeit", "-alias", "demo", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=Java All-in-One Demo", "-validity", "30");
        Files.copy(W.resolve("fat.jar"), W.resolve("signed.jar"), StandardCopyOption.REPLACE_EXISTING);
        System.out.println("   " + exec(BIN + "/jarsigner", "-keystore", ks, "-storepass", "changeit", "signed.jar", "demo").lines().findFirst().orElse(""));
        try (ZipFile z = new ZipFile(W.resolve("signed.jar").toFile())) {
            System.out.println("   서명 뒤 META-INF: " + Collections.list(z.entries()).stream().map(ZipEntry::getName).filter(n -> n.startsWith("META-INF/") && !n.endsWith("/")).toList());
            String sf = new String(z.getInputStream(z.getEntry("META-INF/DEMO.SF")).readAllBytes(), StandardCharsets.UTF_8);
            sf.lines().limit(8).forEach(l -> System.out.println("     DEMO.SF | " + (l.length() > 80 ? l.substring(0, 80) + "…" : l)));
        }
        String verify = exec(BIN + "/jarsigner", "-verify", "signed.jar");
        System.out.println("   jarsigner -verify → " + verify.lines().filter(l -> l.contains("verified") || l.contains("unsigned") || l.contains("self-signed")).findFirst().orElse(verify.strip()));
        run("서명된 JAR 실행", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "signed.jar");
        // 변조: lib/Greeting.class의 문자열 바이트 하나를 바꿔 다시 압축
        Path tampered = W.resolve("tampered.jar");
        try (ZipFile z = new ZipFile(W.resolve("signed.jar").toFile()); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(tampered))) {
            for (ZipEntry e : Collections.list(z.entries())) {
                byte[] b = z.getInputStream(e).readAllBytes();
                if (e.getName().equals("lib/Greeting.class")) {
                    String s = new String(b, StandardCharsets.ISO_8859_1).replace("lib.jar", "LIB.JAR");
                    b = s.getBytes(StandardCharsets.ISO_8859_1);
                }
                out.putNextEntry(new ZipEntry(e.getName()));
                out.write(b);
                out.closeEntry();
            }
        }
        System.out.println("   lib/Greeting.class 안의 문자열 \"lib.jar\" → \"LIB.JAR\"로 바꾼 tampered.jar");
        run("변조된 JAR 실행", BIN + "/java", "-Dstdout.encoding=UTF-8", "-jar", "tampered.jar");
        String v2 = exec(BIN + "/jarsigner", "-verify", "tampered.jar");
        System.out.println("   jarsigner -verify → " + v2.lines().filter(l -> !l.isBlank()).findFirst().orElse("").strip());
    }

    // ── ⑦ 재현 가능한 빌드 ─────────────────────────────────
    static void reproducible() throws Exception {
        System.out.println("\n⑦ 재현 가능한 빌드 — 같은 클래스로 두 번 만들기");
        for (String date : new String[] { null, "2026-01-01T00:00:00Z" }) {
            List<String> hashes = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                Path p = W.resolve("r" + i + ".jar");
                List<String> args = new ArrayList<>(List.of("--create", "--file", p.toString(), "--main-class", "app.Main"));
                if (date != null) args.addAll(List.of("--date", date));
                args.addAll(List.of("-C", W.resolve("classes").toString(), "app"));
                tool(JAR, args.toArray(String[]::new));
                hashes.add(sha(p));
                Thread.sleep(2100);                                     // ZIP 시각은 2초 단위
            }
            System.out.println("   " + (date == null ? "기본       " : "--date " + date) + " → " + hashes + " 같음? " + hashes.get(0).equals(hashes.get(1)));
        }
    }

    // ── 도우미 ─────────────────────────────────────────────
    static void tool(ToolProvider t, String... args) {
        StringWriter err = new StringWriter();
        int rc = t.run(new PrintWriter(System.out), new PrintWriter(err), args);
        if (rc != 0) throw new IllegalStateException(t.name() + " 실패: " + err);
    }
    static void writeManifest(String name, String content) throws IOException { Files.writeString(W.resolve(name), content); }
    static void run(String label, String... cmd) throws Exception {
        System.out.println("   $ " + label);
        exec(cmd).lines().forEach(l -> System.out.println("     " + l));
    }
    static String exec(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).map(l -> l.replace(W.toAbsolutePath().toString(), "work").replaceAll("\tat .*", "").replaceAll("@[0-9a-f]{6,}", "@…"))
                .filter(l -> !l.isBlank() && !l.strip().startsWith("...")).limit(4).collect(Collectors.joining("\n"));
    }
    static String sha(Path p) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p))).substring(0, 12); }
    static void clean(Path d) throws IOException {
        if (!Files.exists(d)) return;
        try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
}
