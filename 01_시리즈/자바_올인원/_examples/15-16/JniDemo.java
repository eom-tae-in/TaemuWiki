import java.lang.classfile.*;
import java.lang.reflect.AccessFlag;
import java.net.URI;
import java.nio.file.*;
import java.util.*;

/**
 * 15-16 JNI와 네이티브 메서드 — javac -h로 헤더, gcc로 라이브러리, 호출·배열·문자열·콜백·예외,
 * 호출 비용, JVM을 죽이는 C 코드, JEP 472 경고, java.base의 네이티브 메서드 수.
 *   javac -d out JniDemo.java && java -Dstdout.encoding=UTF-8 -cp out JniDemo        (gcc 필요)
 */
public class JniDemo {
    static final Path HOME = Path.of(System.getProperty("java.home"));
    static final String JAVA = HOME.resolve("bin/java").toString();

    public static void main(String[] a) throws Exception {
        Path src = Path.of("native").toAbsolutePath(), w = Files.createTempDirectory("jni");
        System.out.println("① javac -h 가 만든 헤더(일부)");
        sh(List.of(HOME.resolve("bin/javac").toString(), "-encoding", "UTF-8", "-h", w.toString(), "-d", w.toString(), src.resolve("Native.java").toString()));
        Files.readAllLines(w.resolve("Native.h")).stream().filter(l -> l.startsWith("JNIEXPORT")).limit(3).forEach(l -> System.out.println("   " + l));
        sh(List.of("gcc", "-shared", "-fPIC", "-O2", "-I" + HOME.resolve("include"), "-I" + HOME.resolve("include/linux"), "-I" + w, "-o", w.resolve("libdemo.so").toString(), src.resolve("demo.c").toString()));
        System.out.println("   → gcc로 libdemo.so 빌드 (" + Files.size(w.resolve("libdemo.so")) + " B)");

        String lib = "-Djava.library.path=" + w, cp = w.toString(), ok = "--enable-native-access=ALL-UNNAMED";
        System.out.println("② 기본 동작 — 값, 배열, 문자열, 콜백, 예외");
        for (String l : run(List.of(JAVA, ok, lib, "-cp", cp, "Native", "basic"))) System.out.println("   " + l);
        System.out.println("③ 호출 비용 (같은 JVM, 5,000만 번)");
        for (String l : run(List.of(JAVA, ok, lib, "-cp", cp, "Native", "bench"))) System.out.println("   " + l);
        System.out.println("④ 자바 24+의 네이티브 접근 경고 (JEP 472)");
        System.out.println("   [옵션 없음]");
        for (String l : run(List.of(JAVA, lib, "-cp", cp, "Native", "load"))) System.out.println("     " + l);
        System.out.println("   [--enable-native-access=ALL-UNNAMED]");
        for (String l : run(List.of(JAVA, ok, lib, "-cp", cp, "Native", "load"))) System.out.println("     " + l);
        System.out.println("   [--illegal-native-access=deny]");
        for (String l : run(List.of(JAVA, "--illegal-native-access=deny", lib, "-cp", cp, "Native", "load")).stream().limit(2).toList()) System.out.println("     " + l);
        System.out.println("⑤ 라이브러리를 못 찾으면");
        for (String l : run(List.of(JAVA, ok, "-cp", cp, "Native", "load")).stream().filter(l -> l.contains("Error") || l.contains("Exception")).limit(1).toList()) System.out.println("   " + l.replace(System.getProperty("java.library.path", ""), "…"));
        System.out.println("⑥ C 코드가 널 포인터를 읽으면 (새 JVM)");
        List<String> crash = run(List.of(JAVA, ok, lib, "-XX:ErrorFile=" + w.resolve("hs_err.log"), "-cp", cp, "Native", "crash"));
        crash.stream().filter(l -> l.startsWith("C에서") || l.contains("fatal error") || l.contains("SIGSEGV") || l.contains("Problematic frame") || l.startsWith("# C  ") || l.contains("error report file")).limit(6)
                .forEach(l -> System.out.println("   " + l.replace(w.toString(), "/tmp/…")));
        nativesInBase();
    }

    // ───────────── ⑦ JDK 자신의 네이티브 메서드 ─────────────
    static void nativesInBase() throws Exception {
        System.out.println("⑦ java.base 모듈의 native 메서드 (jrt 파일 시스템 + ClassFile API)");
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        int classes = 0, natives = 0; Map<String, Integer> top = new TreeMap<>();
        try (var s = Files.walk(jrt.getPath("/modules/java.base"))) {
            for (Path p : s.filter(x -> x.toString().endsWith(".class")).toList()) {
                ClassModel cm = ClassFile.of().parse(Files.readAllBytes(p)); classes++;
                for (MethodModel m : cm.methods()) if (m.flags().has(AccessFlag.NATIVE)) {
                    natives++; top.merge(cm.thisClass().asInternalName().replace('/', '.'), 1, Integer::sum);
                }
            }
        }
        System.out.printf("   클래스 %,d개 · native 메서드 %,d개%n", classes, natives);
        top.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
                .forEach(e -> System.out.println("   " + e.getValue() + "개  " + e.getKey()));
    }

    static void sh(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        if (p.waitFor() != 0) throw new IllegalStateException(cmd.get(0) + " 실패:\n" + out);
    }
    static List<String> run(List<String> cmd) throws Exception {
        List<String> c = new ArrayList<>(cmd); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
