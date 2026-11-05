import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.eclipse.aether.*;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
import org.eclipse.aether.graph.*;
import org.eclipse.aether.impl.DefaultServiceLocator;
import org.eclipse.aether.repository.*;
import org.eclipse.aether.resolution.*;
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
import org.eclipse.aether.spi.connector.transport.TransporterFactory;
import org.eclipse.aether.transport.file.FileTransporterFactory;
import org.eclipse.aether.util.version.GenericVersionScheme;
import org.eclipse.aether.version.VersionRange;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.zip.*;

/**
 * 20-08 의존성 관리와 공급망 보안 — 파일 저장소 + Maven 해석 엔진 + 설치된 Gradle(오프라인)로
 *   ① BOM: Maven 관리 버전 vs Gradle platform / enforcedPlatform
 *   ② 버전 범위: 저장소에 새 버전이 올라오면 빌드가 바뀜, Gradle 잠금 파일
 *   ③ 무결성: 체크섬(Maven), 검증 메타데이터(Gradle), PGP 서명(gpg)
 *   ④ 미니 SBOM과 (가짜) 취약점 권고 대조
 *   ⑤ 재현 가능한 빌드: jar --date, Gradle 아카이브 설정
 *   java -cp "$MAVEN_HOME/lib/*" -Dstdout.encoding=UTF-8 SupplyChainLab.java
 */
@SuppressWarnings("deprecation")
public class SupplyChainLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final Path REPO = W.resolve("repo"), G = W.resolve("g");
    static final Map<String, List<String>> VERSIONS = new TreeMap<>();

    public static void main(String[] a) throws Exception {
        clean(W);
        repo();
        gradleProject();
        bom();
        ranges();
        integrity();
        sbom();
        reproducible();
        gradle("--stop");
    }

    // ── 파일 저장소 (POM·jar·maven-metadata.xml, 모두 .sha1 포함) ─────────
    static void repo() throws Exception {
        for (String v : List.of("1.0", "1.5", "1.9", "2.0-rc1", "2.0")) publish("money", v, List.of());
        publish("lib-b", "1.0", List.of("money:2.0"));
        String bom = "<project><modelVersion>4.0.0</modelVersion><groupId>com.acme</groupId><artifactId>acme-bom</artifactId><version>1.0</version>"
                + "<packaging>pom</packaging><dependencyManagement><dependencies><dependency><groupId>com.acme</groupId><artifactId>money</artifactId>"
                + "<version>1.5</version></dependency></dependencies></dependencyManagement></project>";
        Path d = REPO.resolve("com/acme/acme-bom/1.0");
        Files.createDirectories(d);
        withSha1(d.resolve("acme-bom-1.0.pom"), bom.getBytes(StandardCharsets.UTF_8));
    }
    static void publish(String a, String v, List<String> deps) throws Exception {
        Path d = REPO.resolve("com/acme/" + a + "/" + v);
        Files.createDirectories(d);
        String ds = deps.stream().map(x -> "<dependency><groupId>com.acme</groupId><artifactId>" + x.split(":")[0] + "</artifactId><version>" + x.split(":")[1]
                + "</version></dependency>").collect(Collectors.joining());
        withSha1(d.resolve(a + "-" + v + ".pom"), ("<project><modelVersion>4.0.0</modelVersion><groupId>com.acme</groupId><artifactId>" + a
                + "</artifactId><version>" + v + "</version><dependencies>" + ds + "</dependencies></project>").getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bo)) {
            ZipEntry e = new ZipEntry("com/acme/" + a + "/VERSION");
            e.setTime(0);
            z.putNextEntry(e);
            z.write(v.getBytes(StandardCharsets.UTF_8));
        }
        withSha1(d.resolve(a + "-" + v + ".jar"), bo.toByteArray());
        VERSIONS.computeIfAbsent(a, k -> new ArrayList<>()).add(v);
        String vs = VERSIONS.get(a).stream().map(x -> "<version>" + x + "</version>").collect(Collectors.joining());
        String last = VERSIONS.get(a).getLast();
        withSha1(REPO.resolve("com/acme/" + a + "/maven-metadata.xml"), ("<metadata><groupId>com.acme</groupId><artifactId>" + a + "</artifactId><versioning><latest>"
                + last + "</latest><release>" + last + "</release><versions>" + vs + "</versions><lastUpdated>20261029000000</lastUpdated></versioning></metadata>")
                .getBytes(StandardCharsets.UTF_8));
    }
    static void withSha1(Path p, byte[] b) throws Exception {
        Files.write(p, b);
        Files.writeString(p.resolveSibling(p.getFileName() + ".sha1"), hex("SHA-1", b));
    }

    // ── Gradle 프로젝트 ────────────────────────────────────
    static void gradleProject() throws IOException {
        write(G.resolve("settings.gradle.kts"), """
                rootProject.name = "shop"
                dependencyResolutionManagement { repositories { maven { url = uri("../repo") } } }
                """);
        write(G.resolve("src/main/java/shop/App.java"), "package shop;\npublic class App { public static void main(String[] a) { System.out.println(\"shop\"); } }\n");
    }
    static void build(String deps, String extra) throws IOException {
        String imports = extra.lines().filter(l -> l.startsWith("import ")).map(l -> l + "\n").collect(Collectors.joining());
        String rest = extra.lines().filter(l -> !l.startsWith("import ")).map(l -> l + "\n").collect(Collectors.joining());
        write(G.resolve("build.gradle.kts"), imports + "plugins { java }\ndependencies {\n" + deps + "}\n" + rest);
    }
    static List<String> tree(String conf) throws Exception {
        return gradle("dependencies", "--configuration", conf).lines().filter(l -> l.contains("com.acme")).toList();
    }

    // ── ① BOM ──────────────────────────────────────────────
    static void bom() throws Exception {
        System.out.println("① BOM(acme-bom: money 1.5) + lib-b(→ money 2.0)");
        System.out.println("   Maven: BOM을 import하면 관리 버전이 됨 → money " + mavenMoney(List.of("com.acme:lib-b:1.0"), "1.5"));
        for (String kind : List.of("platform", "enforcedPlatform")) {
            build("    implementation(" + kind + "(\"com.acme:acme-bom:1.0\"))\n    implementation(\"com.acme:money\")\n    implementation(\"com.acme:lib-b:1.0\")\n", "");
            System.out.println("   Gradle " + kind + ":");
            tree("runtimeClasspath").forEach(l -> System.out.println("     " + l));
        }
        build("    implementation(platform(\"com.acme:acme-bom:1.0\"))\n    implementation(\"com.acme:money\")\n", "");
        System.out.println("   Gradle platform, lib-b 없이 (버전 없는 money):");
        tree("runtimeClasspath").forEach(l -> System.out.println("     " + l));
    }

    // ── ② 버전 범위와 잠금 ─────────────────────────────────
    static void ranges() throws Exception {
        System.out.println("\n② 버전 범위 [1.0,2.0) — 저장소: " + VERSIONS.get("money"));
        System.out.println("   Maven 해석 엔진: " + mavenRange("com.acme:money:[1.0,2.0)"));
        build("    implementation(\"com.acme:money:[1.0,2.0)\")\n", "");
        System.out.println("   Gradle: " + tree("runtimeClasspath"));
        publish("money", "1.9.1", List.of());
        System.out.println("   ── 누군가 money 1.9.1을 올림 (코드 변경 없음)");
        System.out.println("   Maven 해석 엔진: " + mavenRange("com.acme:money:[1.0,2.0)"));
        System.out.println("   Gradle: " + tree("runtimeClasspath"));

        System.out.println("   ── Gradle 잠금: dependencyLocking { lockAllConfigurations() } + --write-locks");
        build("    implementation(\"com.acme:money:[1.0,2.0)\")\n", "dependencyLocking { lockAllConfigurations() }\n");
        gradle("dependencies", "--write-locks");
        Files.readAllLines(G.resolve("gradle.lockfile")).forEach(l -> System.out.println("     | " + l));
        publish("money", "1.9.2", List.of());
        System.out.println("   ── money 1.9.2가 또 올라옴");
        System.out.println("   Gradle(잠금): " + tree("runtimeClasspath"));
        gradle("dependencies", "--update-locks", "com.acme:money");
        System.out.println("   --update-locks com.acme:money 후: " + tree("runtimeClasspath"));
        Files.delete(G.resolve("gradle.lockfile"));
    }

    // ── ③ 무결성: 체크섬, 검증 메타데이터, 서명 ───────────
    static void integrity() throws Exception {
        System.out.println("\n③ 무결성 — money-1.9.jar를 서버에서 바꿔치기하면");
        Path jar = REPO.resolve("com/acme/money/1.9/money-1.9.jar");
        byte[] orig = Files.readAllBytes(jar);
        // 서명(배포자가 미리 해 둠)
        Path gh = W.resolve("gnupg");
        Files.createDirectories(gh);
        gpg(gh, "--quick-gen-key", "--passphrase", "", "--pinentry-mode", "loopback", "release@acme.example", "ed25519", "sign", "never");
        gpg(gh, "--armor", "--detach-sign", "--output", jar + ".asc", jar.toString());
        String fpr = gpg(gh, "--with-colons", "--fingerprint", "release@acme.example").lines().filter(l -> l.startsWith("fpr")).findFirst().orElse("").split(":")[9];
        // Gradle 검증 메타데이터
        build("    implementation(\"com.acme:money:1.9\")\n", "");
        gradle("--write-verification-metadata", "sha256", "compileJava");
        System.out.println("   gradle --write-verification-metadata sha256 → gradle/verification-metadata.xml");
        Files.readAllLines(G.resolve("gradle/verification-metadata.xml")).stream().filter(l -> l.contains("money") || l.contains("sha256"))
                .limit(4).forEach(l -> System.out.println("     | " + l.strip()));
        System.out.println("   서명 확인(바꾸기 전): " + verify(gh, jar));

        byte[] evil = Arrays.copyOf(orig, orig.length + 1);              // 한 바이트 덧붙임 (sha1 파일은 그대로)
        Files.write(jar, evil);
        System.out.println("   ── 바꿔치기: jar만 바뀌고 .sha1·.asc는 그대로");
        String g = gradle("compileJava", "--rerun-tasks");
        g.lines().filter(l -> l.contains("verification failed") || l.contains("failed verification") || l.contains("compromised") || l.startsWith("BUILD"))
                .limit(4).forEach(l -> System.out.println("     Gradle | " + l.strip()));
        System.out.println("     Maven  | " + mavenArtifact("com.acme:money:jar:1.9"));
        System.out.println("     gpg    | " + verify(gh, jar));
        System.out.println("   ── 공격자가 .sha1까지 새로 계산해 올리면");
        Files.writeString(jar.resolveSibling("money-1.9.jar.sha1"), hex("SHA-1", evil));
        System.out.println("     Maven  | " + mavenArtifact("com.acme:money:jar:1.9"));
        System.out.println("     gpg    | " + verify(gh, jar));
        System.out.println("   서명 키 지문(검증 메타데이터의 trusted-key에 적는 값): " + fpr.substring(0, 16) + "…");
        Files.write(jar, orig);
        Files.writeString(jar.resolveSibling("money-1.9.jar.sha1"), hex("SHA-1", orig));
        gpgconf(gh);
        delete(G.resolve("gradle"));
    }
    static String verify(Path gh, Path jar) throws Exception {
        String out = gpg(gh, "--verify", jar + ".asc", jar.toString());
        return out.lines().filter(l -> l.contains("Good signature") || l.contains("BAD signature")).map(l -> l.replaceAll("^gpg: ", "")).findFirst().orElse(out.strip());
    }

    // ── ④ 미니 SBOM과 권고 대조 ────────────────────────────
    record Advisory(String id, String ga, String range, String note) {}
    static void sbom() throws Exception {
        System.out.println("\n④ 미니 SBOM (CycloneDX 모양) — money 1.5 직접 + lib-b(→ money 2.0)");
        build("    implementation(\"com.acme:money:1.5\")\n    implementation(\"com.acme:lib-b:1.0\")\n", Files.readString(Path.of("files/mini-sbom.gradle.kts.txt")));
        gradle("miniSbom");
        String json = Files.readString(G.resolve("build/mini-sbom.json"));
        json.lines().forEach(l -> System.out.println("     | " + (l.length() > 110 ? l.substring(0, 107) + "..." : l)));
        // 가짜 권고 데이터베이스 (실제 CVE가 아님)
        List<Advisory> db = List.of(new Advisory("ACME-2026-0001", "com.acme:money", "[1.0,1.9.1)", "반올림 오류로 금액 위조"),
                new Advisory("ACME-2026-0002", "com.acme:lib-b", "[1.0,1.1)", "XML 외부 엔티티"),
                new Advisory("ACME-2026-0003", "com.acme:money", "[2.0-rc1,2.0-rc2)", "후보판 전용 결함"));
        GenericVersionScheme vs = new GenericVersionScheme();
        Matcher m = Pattern.compile("pkg:maven/([^/]+)/([^@]+)@([^\"]+)").matcher(json);
        System.out.println("   가짜 권고 DB와 대조 (purl의 좌표 + 버전 범위):");
        while (m.find()) {
            String ga = m.group(1) + ":" + m.group(2), v = m.group(3);
            List<String> hits = new ArrayList<>();
            for (Advisory ad : db) {
                VersionRange range = vs.parseVersionRange(ad.range);
                if (ad.ga.equals(ga) && range.containsVersion(vs.parseVersion(v))) hits.add(ad.id + " " + ad.range + " " + ad.note);
            }
            System.out.printf("     %-22s %-6s → %s%n", ga, v, hits.isEmpty() ? "해당 없음" : hits);
        }
    }

    // ── ⑤ 재현 가능한 빌드 ────────────────────────────────
    static void reproducible() throws Exception {
        System.out.println("\n⑤ 재현 가능한 빌드 — 같은 소스를 2초 간격으로 두 번 빌드");
        Path r = W.resolve("r");
        write(r.resolve("src/R.java"), "public class R { public static void main(String[] a) { System.out.println(42); } }\n");
        String[] h = new String[4];
        for (int i = 0; i < 2; i++) {
            if (i == 1) Thread.sleep(2100);
            exec(r, "javac", "-d", "c" + i, "src/R.java");
            exec(r, "jar", "--create", "--file", "plain" + i + ".jar", "-C", "c" + i, ".");
            exec(r, "jar", "--create", "--date=2026-01-01T00:00:00Z", "--file", "dated" + i + ".jar", "-C", "c" + i, ".");
        }
        System.out.println("   R.class 두 번 컴파일 결과가 같나: " + Arrays.equals(Files.readAllBytes(r.resolve("c0/R.class")), Files.readAllBytes(r.resolve("c1/R.class"))));
        System.out.println("   jar (기본)        " + sha(r.resolve("plain0.jar")) + "  vs  " + sha(r.resolve("plain1.jar")));
        System.out.println("   jar --date=...    " + sha(r.resolve("dated0.jar")) + "  vs  " + sha(r.resolve("dated1.jar")));

        build("", "");
        for (String mode : List.of("Gradle 8 기본", "재현 설정")) {
            if (mode.equals("재현 설정"))
                build("", "tasks.withType<AbstractArchiveTask>().configureEach {\n    isPreserveFileTimestamps = false\n    isReproducibleFileOrder = true\n}\n");
            for (int i = 0; i < 2; i++) {
                if (i == 1) Thread.sleep(2100);
                gradle("clean", "jar");
                h[i] = sha(G.resolve("build/libs/shop.jar"));
            }
            System.out.printf("   %-17s %s  vs  %s%n", mode, h[0], h[1]);
        }
    }

    // ── Maven 해석 엔진 ───────────────────────────────────
    static int localN = 0;
    static RepositorySystem sys;
    static DefaultRepositorySystemSession session() {
        if (sys == null) {
            DefaultServiceLocator loc = MavenRepositorySystemUtils.newServiceLocator();
            loc.addService(RepositoryConnectorFactory.class, BasicRepositoryConnectorFactory.class);
            loc.addService(TransporterFactory.class, FileTransporterFactory.class);
            sys = loc.getService(RepositorySystem.class);
        }
        DefaultRepositorySystemSession s = MavenRepositorySystemUtils.newSession();
        s.setLocalRepositoryManager(sys.newLocalRepositoryManager(s, new LocalRepository(W.resolve("m2-" + localN++).toFile())));   // 매번 빈 로컬 저장소
        return s;
    }
    static RemoteRepository remote() {
        RepositoryPolicy p = new RepositoryPolicy(true, RepositoryPolicy.UPDATE_POLICY_ALWAYS, RepositoryPolicy.CHECKSUM_POLICY_FAIL);
        return new RemoteRepository.Builder("acme", "default", REPO.toUri().toString()).setPolicy(p).build();
    }
    static String mavenMoney(List<String> deps, String managed) throws Exception {
        CollectRequest r = new CollectRequest();
        r.setRepositories(List.of(remote()));
        for (String d : deps) r.addDependency(new Dependency(new DefaultArtifact(d), "compile"));
        r.addManagedDependency(new Dependency(new DefaultArtifact("com.acme:money:" + managed), "compile"));
        Deque<DependencyNode> todo = new ArrayDeque<>(List.of(sys().collectDependencies(session(), r).getRoot()));
        while (!todo.isEmpty()) {
            DependencyNode n = todo.pop();
            if (n.getArtifact() != null && n.getArtifact().getArtifactId().equals("money")) return n.getArtifact().getVersion();
            todo.addAll(n.getChildren());
        }
        return "?";
    }
    static RepositorySystem sys() { if (sys == null) session(); return sys; }
    static String mavenRange(String coords) throws Exception {
        VersionRangeResult res = sys().resolveVersionRange(session(), new VersionRangeRequest(new DefaultArtifact(coords), List.of(remote()), null));
        return "후보 " + res.getVersions() + " → 가장 높은 " + res.getHighestVersion();
    }
    static String mavenArtifact(String coords) {
        try {
            sys().resolveArtifact(session(), new ArtifactRequest(new DefaultArtifact(coords), List.of(remote()), null));
            return "받음 (검증 통과)";
        } catch (ArtifactResolutionException e) {
            Throwable t = e;
            while (t.getCause() != null) t = t.getCause();
            return t.getClass().getSimpleName() + ": " + t.getMessage().replace(REPO.toUri().toString(), "");
        }
    }

    // ── 도우미 ─────────────────────────────────────────────
    static String gradle(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("gradle", "--console=plain", "--offline"));
        cmd.addAll(List.of(args));
        return exec(G, cmd.toArray(String[]::new));
    }
    static String gpg(Path home, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("gpg", "--homedir", home.toString(), "--batch"));
        cmd.addAll(List.of(args));
        return exec(W, cmd.toArray(String[]::new));
    }
    static void gpgconf(Path home) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("gpgconf", "--kill", "all").redirectErrorStream(true);
        pb.environment().put("GNUPGHOME", home.toString());
        Process p = pb.start(); p.getInputStream().readAllBytes(); p.waitFor();
    }
    static String exec(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static String hex(String alg, byte[] b) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance(alg).digest(b)); }
    static String sha(Path p) throws Exception { return hex("SHA-256", Files.readAllBytes(p)).substring(0, 12); }
    static void write(Path p, String c) throws IOException { Files.createDirectories(p.getParent()); Files.writeString(p, c); }
    static void delete(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
    static void clean(Path d) throws IOException { delete(d); Files.createDirectories(d); }
}
