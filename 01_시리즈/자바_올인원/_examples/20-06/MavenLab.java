import org.apache.maven.model.Model;
import org.apache.maven.model.building.*;
import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.eclipse.aether.*;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
import org.eclipse.aether.graph.*;
import org.eclipse.aether.impl.DefaultServiceLocator;
import org.eclipse.aether.repository.*;
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
import org.eclipse.aether.spi.connector.transport.TransporterFactory;
import org.eclipse.aether.transport.file.FileTransporterFactory;
import org.eclipse.aether.util.graph.manager.DependencyManagerUtils;
import org.eclipse.aether.util.graph.transformer.ConflictResolver;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * 20-06 Maven 핵심 — 설치된 Maven 3.9.11과 그 라이브러리(/opt/maven/lib)만으로, 플러그인을 받지 않고
 *   ① 생명주기 단계와 jar 패키징의 기본 바인딩 (maven-core의 설정 파일에서 읽기)
 *   ② 플러그인이 없으면? — mvn -o validate / compile
 *   ③ 리액터 빌드 순서
 *   ④ 유효 POM — 부모 상속·속성·dependencyManagement·슈퍼 POM 기본값 (maven-model-builder)
 *   ⑤ 의존성 조정 — 가장 가까운 것·먼저 선언한 것·직접 선언·관리·제외·범위 (maven-resolver, 파일 저장소)
 *   java -cp "/opt/maven/lib/*" -Dstdout.encoding=UTF-8 MavenLab.java
 */
public class MavenLab {
    static final Path W = Path.of("work").toAbsolutePath();

    public static void main(String[] a) throws Exception {
        clean(W);
        lifecycle();
        offlineMvn();
        reactor();
        effectivePom();
        mediation();
    }

    // ── ① 생명주기 ─────────────────────────────────────────
    static void lifecycle() throws Exception {
        System.out.println("① 기본 생명주기 23단계와 jar 패키징의 바인딩 (maven-core-3.9.11.jar 안의 설정)");
        String comps = resource("META-INF/plexus/components.xml"), bindings = resource("META-INF/plexus/default-bindings.xml");
        String def = comps.substring(comps.indexOf("<role-hint>default</role-hint>"));
        def = def.substring(0, def.indexOf("</phases>"));
        List<String> phases = Pattern.compile("<phase>([^<]+)</phase>").matcher(def).results().map(m -> m.group(1)).toList();
        String jar = bindings.substring(bindings.indexOf("<role-hint>jar</role-hint>"));
        jar = jar.substring(0, jar.indexOf("</phases>"));
        Map<String, String> bound = new LinkedHashMap<>();
        Matcher m = Pattern.compile("<([a-z-]+)>\\s*([^<]+?)\\s*</\\1>").matcher(jar);
        while (m.find()) if (phases.contains(m.group(1))) bound.put(m.group(1), m.group(2).replace("org.apache.maven.plugins:", ""));
        for (int i = 0; i < phases.size(); i++)
            System.out.printf("   %2d %-24s %s%n", i + 1, phases.get(i), bound.getOrDefault(phases.get(i), "·"));
        System.out.println("   → 23단계 중 플러그인이 붙은 단계 " + bound.size() + "개. 나머지는 이름만 있는 빈 자리");
    }

    // ── ② 오프라인 mvn ─────────────────────────────────────
    static void offlineMvn() throws Exception {
        System.out.println("\n② 플러그인 없이 진짜 mvn을 돌리면 (오프라인, 비어 있는 로컬 저장소)");
        write("p1/pom.xml", pom("com.acme", "hello", "1.0", "jar", "", "", ""));
        write("p1/src/main/java/com/acme/Hello.java", "package com.acme; public class Hello {}");
        mvn("p1", "validate");
        mvn("p1", "compile");
        System.out.println("   로컬 저장소에 생긴 것: " + (Files.exists(W.resolve("m2")) ? listRel(W.resolve("m2")) : "없음"));
    }

    // ── ③ 리액터 ───────────────────────────────────────────
    static void reactor() throws Exception {
        System.out.println("\n③ 리액터 — <modules>에 app, core, api 순서로 적었을 때");
        write("multi/pom.xml", pom("com.acme", "shop-parent", "1.0", "pom", "", "", "<modules><module>app</module><module>core</module><module>api</module></modules>"));
        String parent = "<parent><groupId>com.acme</groupId><artifactId>shop-parent</artifactId><version>1.0</version></parent>";
        write("multi/api/pom.xml", pomChild(parent, "api", ""));
        write("multi/core/pom.xml", pomChild(parent, "core", dep("com.acme", "api", "${project.version}", null)));
        write("multi/app/pom.xml", pomChild(parent, "app", dep("com.acme", "core", "${project.version}", null)));
        mvn("multi", "validate");
    }

    // ── ④ 유효 POM ─────────────────────────────────────────
    static void effectivePom() throws Exception {
        System.out.println("\n④ 유효 POM — 부모 + 자식 + 슈퍼 POM을 합친 결과 (maven-model-builder)");
        write("eff/pom.xml", """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.acme</groupId><artifactId>company-parent</artifactId><version>7</version><packaging>pom</packaging>
                  <properties><java.version>25</java.version><money.version>2.0</money.version><maven.compiler.release>${java.version}</maven.compiler.release></properties>
                  <dependencyManagement><dependencies>
                    <dependency><groupId>com.acme</groupId><artifactId>money</artifactId><version>${money.version}</version></dependency>
                  </dependencies></dependencyManagement>
                </project>
                """);
        write("eff/order/pom.xml", """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <parent><groupId>com.acme</groupId><artifactId>company-parent</artifactId><version>7</version></parent>
                  <artifactId>order-service</artifactId><version>1.3.0-SNAPSHOT</version>
                  <properties><money.version>2.1</money.version></properties>
                  <dependencies><dependency><groupId>com.acme</groupId><artifactId>money</artifactId></dependency></dependencies>
                </project>
                """);
        DefaultModelBuildingRequest r = new DefaultModelBuildingRequest();
        r.setPomFile(W.resolve("eff/order/pom.xml").toFile());
        r.setValidationLevel(ModelBuildingRequest.VALIDATION_LEVEL_MINIMAL);
        r.setProcessPlugins(false);
        r.setSystemProperties(System.getProperties());
        ModelBuildingResult res = new DefaultModelBuilderFactory().newInstance().build(r);
        Model e = res.getEffectiveModel();
        System.out.println("   좌표 " + e.getGroupId() + ":" + e.getArtifactId() + ":" + e.getVersion() + " · packaging " + e.getPackaging() + "   ← groupId는 부모에게서, packaging은 기본값 jar");
        System.out.println("   속성 java.version=" + e.getProperties().getProperty("java.version") + " · money.version=" + e.getProperties().getProperty("money.version")
                + " · maven.compiler.release=" + e.getProperties().getProperty("maven.compiler.release"));
        e.getDependencies().forEach(d -> System.out.println("   의존성 " + d.getGroupId() + ":" + d.getArtifactId() + ":" + d.getVersion() + " 범위 " + d.getScope() + "   ← 버전·범위를 안 적었는데 채워짐"));
        System.out.println("   build.directory=" + rel(e.getBuild().getDirectory()) + " · outputDirectory=" + rel(e.getBuild().getOutputDirectory())
                + " · sourceDirectory=" + rel(e.getBuild().getSourceDirectory()) + " · finalName=" + e.getBuild().getFinalName());
        e.getRepositories().forEach(rp -> System.out.println("   저장소 " + rp.getId() + " " + rp.getUrl() + " · 스냅숏 허용? " + rp.getSnapshots().isEnabled() + "   ← 슈퍼 POM"));
        System.out.println("   상속 사슬: " + res.getModelIds().stream().map(id -> id.isEmpty() ? "(슈퍼 POM)" : id).toList());
    }

    // ── ⑤ 의존성 조정 ──────────────────────────────────────
    static RepositorySystem system;
    static RemoteRepository repo;

    @SuppressWarnings("deprecation")
    static void mediation() throws Exception {
        System.out.println("\n⑤ 의존성 조정 — 파일 저장소(work/repo)에 가짜 라이브러리를 올려 maven-resolver로 트리 만들기");
        publish("money", "1.0", "");
        publish("money", "2.0", "");
        publish("lib-a", "1.0", dep("com.acme", "money", "1.0", null));
        publish("lib-c", "1.0", dep("com.acme", "money", "2.0", null));
        publish("lib-b", "1.0", dep("com.acme", "lib-c", "1.0", null));
        publish("lib-d", "1.0", dep("com.acme", "money", "2.0", null));
        publish("test-kit", "1.0", dep("com.acme", "assert-core", "1.0", null));
        publish("assert-core", "1.0", "");
        publish("servlet-api", "4.0", "");
        publish("web-lib", "1.0", dep("com.acme", "servlet-api", "4.0", "provided") + dep("com.acme", "pdf-engine", "1.0", "compile", true));
        publish("pdf-engine", "1.0", "");

        DefaultServiceLocator locator = MavenRepositorySystemUtils.newServiceLocator();
        locator.addService(RepositoryConnectorFactory.class, BasicRepositoryConnectorFactory.class);
        locator.addService(TransporterFactory.class, FileTransporterFactory.class);
        system = locator.getService(RepositorySystem.class);
        repo = new RemoteRepository.Builder("acme", "default", W.resolve("repo").toUri().toString()).build();

        tree("ⓐ 가장 가까운 것이 이김 — lib-a(→money 1.0), lib-b(→lib-c→money 2.0)", List.of(d("lib-a", "1.0"), d("lib-b", "1.0")), List.of());
        tree("ⓑ 깊이가 같으면 먼저 선언한 것 — lib-a(→1.0), lib-d(→2.0)", List.of(d("lib-a", "1.0"), d("lib-d", "1.0")), List.of());
        tree("ⓑ' 순서만 바꿈 — lib-d, lib-a", List.of(d("lib-d", "1.0"), d("lib-a", "1.0")), List.of());
        tree("ⓒ 직접 선언이 이김 — money 2.0을 직접", List.of(d("lib-a", "1.0"), d("money", "2.0")), List.of());
        tree("ⓓ dependencyManagement로 고정 — money 2.0 관리", List.of(d("lib-a", "1.0"), d("lib-b", "1.0")), List.of(d("money", "2.0")));
        Dependency excl = d("lib-a", "1.0").setExclusions(List.of(new Exclusion("com.acme", "money", "*", "*")));
        tree("ⓔ 제외 — lib-a에서 money를 빼면", List.of(excl, d("lib-b", "1.0")), List.of());
        tree("ⓕ 범위 — test-kit은 test, web-lib(→servlet-api provided, pdf-engine optional)", List.of(new Dependency(new DefaultArtifact("com.acme:test-kit:1.0"), "test"), d("web-lib", "1.0")), List.of());
        System.out.println("     (web-lib의 POM에는 servlet-api:4.0:provided와 pdf-engine:1.0 optional이 있지만 전이되지 않아 트리에 없음)");
    }
    static Dependency d(String a, String v) { return new Dependency(new DefaultArtifact("com.acme:" + a + ":" + v), "compile"); }
    static void tree(String title, List<Dependency> deps, List<Dependency> managed) throws Exception {
        DefaultRepositorySystemSession s = MavenRepositorySystemUtils.newSession();
        s.setLocalRepositoryManager(system.newLocalRepositoryManager(s, new LocalRepository(W.resolve("local").toFile())));
        s.setConfigProperty(ConflictResolver.CONFIG_PROP_VERBOSE, true);
        s.setConfigProperty(DependencyManagerUtils.CONFIG_PROP_VERBOSE, true);
        s.setOffline(false);
        CollectRequest req = new CollectRequest();
        req.setRootArtifact(new DefaultArtifact("com.acme:app:1.0"));
        req.setDependencies(deps);
        req.setManagedDependencies(managed);
        req.setRepositories(List.of(repo));
        DependencyNode root = system.collectDependencies(s, req).getRoot();
        System.out.println("   " + title);
        print(root, "     ", true);
    }
    static void print(DependencyNode n, String indent, boolean isRoot) {
        if (!isRoot) {
            Dependency dep = n.getDependency();
            StringBuilder sb = new StringBuilder(indent + dep.getArtifact().getArtifactId() + ":" + dep.getArtifact().getVersion() + ":" + dep.getScope());
            if (dep.isOptional()) sb.append(" (optional)");
            Object winner = n.getData().get(ConflictResolver.NODE_DATA_WINNER);
            if (winner instanceof DependencyNode w) sb.append(w.getArtifact().getVersion().equals(dep.getArtifact().getVersion()) ? "   (생략 — 중복)" : "   (생략 — " + w.getArtifact().getVersion() + "과 충돌)");
            String pre = DependencyManagerUtils.getPremanagedVersion(n);
            if (pre != null) sb.append("   (원래 ").append(pre).append(" → 관리로 ").append(dep.getArtifact().getVersion()).append(")");
            System.out.println(sb);
        }
        for (DependencyNode c : n.getChildren()) print(c, isRoot ? indent : indent + "  ", false);
    }

    // ── 저장소·POM 만들기 ───────────────────────────────────
    static void publish(String artifact, String version, String deps) throws Exception {
        Path dir = W.resolve("repo/com/acme/" + artifact + "/" + version);
        Files.createDirectories(dir);
        Path pomFile = dir.resolve(artifact + "-" + version + ".pom"), jarFile = dir.resolve(artifact + "-" + version + ".jar");
        Files.writeString(pomFile, pom("com.acme", artifact, version, "jar", deps, "", ""));
        try (var out = new java.util.zip.ZipOutputStream(Files.newOutputStream(jarFile))) { out.putNextEntry(new java.util.zip.ZipEntry("META-INF/")); }
        for (Path f : List.of(pomFile, jarFile))                       // 저장소의 체크섬 파일(.sha1) — 없으면 resolver가 경고
            Files.writeString(Path.of(f + ".sha1"), HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(f))));
    }
    static String pom(String g, String a, String v, String packaging, String deps, String extra, String modules) {
        return "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><modelVersion>4.0.0</modelVersion><groupId>" + g + "</groupId><artifactId>" + a
                + "</artifactId><version>" + v + "</version><packaging>" + packaging + "</packaging>" + modules + extra
                + (deps.isEmpty() ? "" : "<dependencies>" + deps + "</dependencies>") + "</project>\n";
    }
    static String pomChild(String parent, String a, String deps) {
        return "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><modelVersion>4.0.0</modelVersion>" + parent + "<artifactId>" + a + "</artifactId>"
                + (deps.isEmpty() ? "" : "<dependencies>" + deps + "</dependencies>") + "</project>\n";
    }
    static String dep(String g, String a, String v, String scope) { return dep(g, a, v, scope, false); }
    static String dep(String g, String a, String v, String scope, boolean optional) {
        return "<dependency><groupId>" + g + "</groupId><artifactId>" + a + "</artifactId><version>" + v + "</version>"
                + (scope == null ? "" : "<scope>" + scope + "</scope>") + (optional ? "<optional>true</optional>" : "") + "</dependency>";
    }

    // ── 도우미 ─────────────────────────────────────────────
    static String resource(String name) throws IOException {
        try (var jar = new java.util.jar.JarFile("/opt/maven/lib/maven-core-3.9.11.jar")) { return new String(jar.getInputStream(jar.getEntry(name)).readAllBytes(), StandardCharsets.UTF_8); }
    }
    static void mvn(String dir, String goal) throws Exception {
        System.out.println("   $ mvn -o " + goal + "   (" + dir + ")");
        long t = System.nanoTime();
        Process p = new ProcessBuilder("/opt/maven/bin/mvn", "-o", "-B", "-Dmaven.repo.local=" + W.resolve("m2"), goal).directory(W.resolve(dir).toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int rc = p.waitFor();
        out.lines().filter(l -> !l.startsWith("Picked up") && (l.contains("BUILD") || l.contains("Reactor Build Order") || l.matches("\\[INFO\\] (shop-parent|api|core|app) .*")
                        || l.contains("[ERROR] Plugin") || l.contains("offline mode") || l.contains("Total time") || l.contains("Building hello")))
                .limit(8).forEach(l -> System.out.println("     " + (l.length() > 190 ? l.substring(0, 190) + "…" : l)));
        System.out.println("     (종료 코드 " + rc + " · " + (System.nanoTime() - t) / 1_000_000 + " ms)");
    }
    static String listRel(Path d) throws IOException { try (Stream<Path> s = Files.walk(d)) { return s.filter(Files::isRegularFile).map(p -> d.relativize(p).toString()).toList().toString(); } }
    static String rel(String p) { return p.replace(W.toString() + "/", "").replace(W.toString(), "work"); }
    static void write(String rel, String c) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, c); }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
