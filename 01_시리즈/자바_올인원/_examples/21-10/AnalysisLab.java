import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * 21-10 정적 분석 도구 — 같은 코드를 세 층에서 읽기
 *   ① javac -Xlint:all (컴파일러의 경고)
 *   ② 미니 Error Prone: javac 플러그인으로 구문 나무 + 타입 보기
 *   ③ 미니 SpotBugs: 컴파일된 바이트코드 보기 (ClassFile API)
 *   ④ 미니 Checkstyle: 소스 텍스트의 모양 보기
 *   java -Dstdout.encoding=UTF-8 AnalysisLab.java
 */
public class AnalysisLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String BIN = Path.of(System.getProperty("java.home"), "bin").toString();
    static final String SRC = "src/shop/Buggy.java";

    public static void main(String[] a) throws Exception {
        if (Files.exists(W)) try (Stream<Path> s = Files.walk(W)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(W);

        System.out.println("① javac -Xlint:all");
        show(run(BIN + "/javac", "-J-Dstderr.encoding=UTF-8", "-J-Dstdout.encoding=UTF-8", "-encoding", "UTF-8", "-Xlint:all", "-d", W.resolve("c1").toString(), SRC));

        System.out.println("\n② 미니 Error Prone (javac 플러그인)");
        run(BIN + "/javac", "-encoding", "UTF-8", "-d", W.resolve("plugin").toString(), "plugin/mini/MiniProne.java");
        Files.createDirectories(W.resolve("plugin/META-INF/services"));
        Files.copy(Path.of("plugin/META-INF/services/com.sun.source.util.Plugin"), W.resolve("plugin/META-INF/services/com.sun.source.util.Plugin"));
        run(BIN + "/jar", "--create", "--file", W.resolve("mini-prone.jar").toString(), "-C", W.resolve("plugin").toString(), ".");
        show(run(BIN + "/javac", "-J-Dstderr.encoding=UTF-8", "-J-Dstdout.encoding=UTF-8", "-encoding", "UTF-8", "-processorpath", W.resolve("mini-prone.jar").toString(), "-Xplugin:MiniProne", "-d", W.resolve("c2").toString(), SRC));

        System.out.println("\n③ 미니 SpotBugs (바이트코드)");
        bytecode(W.resolve("c2/shop/Buggy.class"));

        System.out.println("\n④ 미니 Checkstyle (소스 텍스트)");
        text(Path.of(SRC));
    }

    static void bytecode(Path cls) throws Exception {
        ClassModel cm = ClassFile.of().parse(Files.readAllBytes(cls));
        Set<String> touched = new HashSet<>();
        for (MethodModel m : cm.methods()) {
            List<CodeElement> els = m.code().map(c -> c.elementList()).orElse(List.of());
            int line = 0;
            Instruction prev = null;
            for (CodeElement e : els) {
                if (e instanceof LineNumber ln) { line = ln.line(); continue; }
                if (!(e instanceof Instruction ins)) continue;
                if (ins instanceof FieldInstruction f && f.owner().asInternalName().equals(cm.thisClass().asInternalName())) touched.add(f.name().stringValue());
                if (ins instanceof InvokeInstruction inv && inv.opcode() == Opcode.INVOKESPECIAL && inv.owner().asInternalName().equals("java/math/BigDecimal")
                        && inv.name().equalsString("<init>") && inv.type().equalsString("(D)V"))
                    System.out.printf("     | %d행 [DMI_BIGDECIMAL_CONSTRUCTED_FROM_DOUBLE] new BigDecimal(double) — 0.1이 정확히 0.1이 아님%n", line);
                if ((ins.opcode() == Opcode.POP || ins.opcode() == Opcode.POP2) && prev instanceof InvokeInstruction inv
                        && Set.of("java/lang/String", "java/math/BigDecimal").contains(inv.owner().asInternalName()))
                    System.out.printf("     | %d행 [RV_RETURN_VALUE_IGNORED] %s.%s()의 결과를 바로 pop%n", line, inv.owner().asInternalName().replaceAll(".*/", ""), inv.name().stringValue());
                if ((ins.opcode() == Opcode.IDIV || ins.opcode() == Opcode.IREM) && prev != null && prev.opcode() == Opcode.ICONST_0)
                    System.out.printf("     | %d행 [ICAST_IDIV_BY_ZERO 흉내] 상수 0으로 나눔%n", line);
                prev = ins;
            }
        }
        for (FieldModel f : cm.fields())
            if (f.flags().has(java.lang.reflect.AccessFlag.PRIVATE) && !touched.contains(f.fieldName().stringValue()))
                System.out.printf("     | 필드 %s [UUF_UNUSED_FIELD] 아무 데서도 읽고 쓰지 않음%n", f.fieldName().stringValue());
    }

    static void text(Path src) throws Exception {
        List<String> lines = Files.readAllLines(src, StandardCharsets.UTF_8);
        Pattern constant = Pattern.compile("static\\s+final\\s+\\w+\\s+(\\w+)\\s*=");
        for (int i = 0; i < lines.size(); i++) {
            String full = lines.get(i), l = full.replaceAll("//.*", "").stripTrailing();     // 주석은 빼고 코드만
            Matcher m = constant.matcher(l);
            if (m.find() && !m.group(1).matches("[A-Z][A-Z0-9_]*")) System.out.printf("     | %d행 [ConstantName] 상수 '%s'는 대문자_밑줄이어야 해요%n", i + 1, m.group(1));
            if (full.length() > 100) System.out.printf("     | %d행 [LineLength] %d자 (최대 100)%n", i + 1, full.length());
            if (l.matches(".*\\bcase\\b.*:.*;$") && !l.contains("break") && !l.contains("return") && i + 1 < lines.size() && lines.get(i + 1).contains("case "))
                System.out.printf("     | %d행 [FallThrough] case가 break 없이 다음 case로%n", i + 1);
            if (l.contains("catch") && l.matches(".*catch\\s*\\([^)]*\\)\\s*\\{\\s*\\}.*")) System.out.printf("     | %d행 [EmptyBlock] 빈 catch 블록%n", i + 1);
        }
    }

    static void show(String out) {
        out.lines().filter(l -> l.contains("warning") || l.contains("error")).map(l -> l.replace(W + "/", "").replaceAll("^src/shop/", ""))
                .forEach(l -> System.out.println("     | " + l));
    }
    static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
}
