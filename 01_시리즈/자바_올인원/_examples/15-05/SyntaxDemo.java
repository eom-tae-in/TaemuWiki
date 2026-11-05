import java.lang.classfile.*;
import java.lang.classfile.attribute.CodeAttribute;
import java.nio.file.*;
import java.util.*;

/**
 * 15-05 바이트코드로 보는 자바 문법 — Syntax.java를 컴파일해 메서드마다 javap -c 결과와 크기를 보여 줘요.
 *   javac -d out Syntax.java SyntaxDemo.java && java -Dstdout.encoding=UTF-8 -cp out SyntaxDemo
 */
public class SyntaxDemo {
    public static void main(String[] a) throws Exception {
        Path cls = Path.of(System.getProperty("java.class.path").split(java.io.File.pathSeparator)[0]);
        String jp = Path.of(System.getProperty("java.home"), "bin", "javap").toString();
        String[] targets = a.length > 0 ? a : new String[] { "sumArray", "sumList", "dense", "sparse", "str", "color", "dow", "tryFinally", "boxing", "concat", "sync", "check", "pattern", "lambda" };
        ClassModel cm = ClassFile.of().parse(Files.readAllBytes(cls.resolve("Syntax.class")));
        for (String t : targets) {
            MethodModel m = cm.methods().stream().filter(x -> x.methodName().equalsString(t)).findFirst().orElseThrow();
            CodeAttribute code = (CodeAttribute) m.code().orElseThrow();
            long ins = 0;
            for (CodeElement e : code) if (e instanceof Instruction) ins++;
            System.out.printf("■ %s%s · 바이트코드 %d바이트 · 명령 %d개 · 예외 표 %d줄%n", t, m.methodType().stringValue(), code.codeLength(), ins, code.exceptionHandlers().size());
            Process p = new ProcessBuilder(jp, "-c", "-p", "-J-Dstdout.encoding=UTF-8", "-cp", cls.toString(), "Syntax").redirectErrorStream(true).start();
            List<String> lines = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
            p.waitFor();
            boolean in = false;
            for (String l : lines) {
                if (l.matches("\\s+(static |public |private )*[\\w.<>\\[\\], ]+ " + t + "\\(.*")) { in = true; continue; }
                if (in && l.isBlank()) break;
                if (in && !l.strip().equals("Code:")) System.out.println("   " + l.strip());
            }
        }
        // 레코드가 만든 메서드
        Process p = new ProcessBuilder(jp, "-c", "-p", "-cp", cls.toString(), "Syntax$Point").redirectErrorStream(true).start();
        System.out.println("■ record Point(int x, int y)의 toString·hashCode·equals 몸체:");
        new String(p.getInputStream().readAllBytes()).lines().filter(l -> l.contains("invokedynamic") || l.matches("\\s+public (final )?\\w+.* (toString|hashCode|equals)\\(.*")).forEach(l -> System.out.println("   " + l.strip()));
        p.waitFor();
        // 클래스 파일 목록 — javac가 만든 것들
        try (var s = Files.list(cls)) {
            System.out.println("■ Syntax.java 하나에서 나온 클래스 파일: " + s.map(f -> f.getFileName().toString()).filter(n -> n.startsWith("Syntax")).sorted().toList());
        }
    }
}
