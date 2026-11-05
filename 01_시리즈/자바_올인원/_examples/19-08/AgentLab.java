import com.sun.tools.attach.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.stream.*;

/**
 * 19-08 Java Agent와 Instrumentation — 에이전트 JAR을 만들고 자식 JVM에 붙여 봐요.
 *   ① 정적 에이전트 (-javaagent)  ② 동적 로딩(Attach API) + 재변환 + JDK 21 경고
 *   ③ -XX:+EnableDynamicAgentLoading / -XX:-EnableDynamicAgentLoading  ④ 자기 자신에 붙기
 *   javac -d out agent/*.java app/*.java AgentLab.java && java -Dstdout.encoding=UTF-8 -cp out AgentLab
 */
public class AgentLab {
    static final Path OUT = Path.of("out"), JAR = OUT.resolve("timing-agent.jar");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        buildJar();
        System.out.println("\n① 정적 에이전트 — java -javaagent:timing-agent.jar=app.Shop -cp out app.App");
        run(List.of(JAVA, "-javaagent:" + JAR + "=app.Shop", "-Dstdout.encoding=UTF-8", "-cp", OUT.toString(), "app.App"), null);
        System.out.println("   비교: 에이전트 없이");
        run(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-cp", OUT.toString(), "app.App"), null);

        System.out.println("\n② 동적 로딩 — 실행 중인 JVM에 붙기 (기본 설정)");
        dynamic(List.of());
        System.out.println("\n③ -XX:+EnableDynamicAgentLoading (도구를 쓴다고 밝힘)");
        dynamic(List.of("-XX:+EnableDynamicAgentLoading"));
        System.out.println("\n③' -XX:-EnableDynamicAgentLoading (동적 로딩 금지)");
        dynamic(List.of("-XX:-EnableDynamicAgentLoading"));

        System.out.println("\n④ 자기 자신에게 붙기");
        try { VirtualMachine.attach(String.valueOf(ProcessHandle.current().pid())); System.out.println("   성공?!"); }
        catch (IOException e) { System.out.println("   " + e.getClass().getSimpleName() + ": " + e.getMessage() + "  (jdk.attach.allowAttachSelf 기본 false)"); }
    }

    static void buildJar() throws IOException {
        Manifest mf = new Manifest();
        Attributes at = mf.getMainAttributes();
        at.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        at.putValue("Premain-Class", "agent.TimingAgent");
        at.putValue("Agent-Class", "agent.TimingAgent");
        at.putValue("Can-Retransform-Classes", "true");
        at.putValue("Can-Redefine-Classes", "true");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(JAR), mf); Stream<Path> files = Files.walk(OUT.resolve("agent"))) {
            for (Path p : files.filter(Files::isRegularFile).toList()) {
                jar.putNextEntry(new JarEntry(OUT.relativize(p).toString().replace(File.separatorChar, '/')));
                jar.write(Files.readAllBytes(p));
                jar.closeEntry();
            }
        }
        System.out.println("에이전트 JAR " + JAR + " · " + Files.size(JAR) + "바이트 · 매니페스트 " + at.entrySet().stream()
                .filter(e -> !e.getKey().toString().equals("Manifest-Version") && !e.getKey().toString().equals("Created-By")).map(e -> e.getKey() + ": " + e.getValue()).toList());
    }

    static void dynamic(List<String> flags) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8"));
        cmd.addAll(flags);
        cmd.addAll(List.of("-cp", OUT.toString(), "app.App", "wait"));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) { if (!line.startsWith("Picked up")) System.out.println("   " + line); if (line.contains("기다려요")) break; }
        VirtualMachine vm = VirtualMachine.attach(String.valueOf(p.pid()));
        try {
            Properties sp = vm.getSystemProperties();
            System.out.println("   (붙음) 대상 JVM java.version " + sp.getProperty("java.version"));
            vm.loadAgent(JAR.toAbsolutePath().toString(), "app.Shop");
            System.out.println("   (loadAgent 성공)");
        } catch (AgentLoadException | AgentInitializationException | IOException e) {
            System.out.println("   (loadAgent 실패) " + e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally { vm.detach(); }
        try (Writer w = new OutputStreamWriter(p.getOutputStream())) { w.write("go\n"); }
        while ((line = r.readLine()) != null) if (!line.startsWith("Picked up")) System.out.println("   " + line);
        p.waitFor();
    }

    static void run(List<String> cmd, String input) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) if (!line.startsWith("Picked up")) System.out.println("   " + line);
        }
        p.waitFor();
    }
}
