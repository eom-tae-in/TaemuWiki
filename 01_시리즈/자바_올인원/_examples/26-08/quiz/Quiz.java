import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/** 26-08 퀴즈 2: 출력 예측 — --release와 클래스 파일 버전, API 검사, 문자열 연결의 모양. 파일은 quiz-work/에만 두고 지워요. */
public class Quiz {
    static final Path W = Path.of("quiz-work");

    static boolean compiles(String release, String body) throws Exception {
        Path dir = Files.createDirectories(W.resolve("r" + release + "-" + Math.abs(body.hashCode())));
        Files.writeString(dir.resolve("A.java"), "public class A { Object m(int n) { return " + body + "; } }");
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter()),
                "--release", release, "-d", dir.toString(), dir.resolve("A.java").toString());
        return rc == 0;
    }

    static ClassModel model(String release, String body) throws Exception {
        compiles(release, body);
        return ClassFile.of().parse(Files.readAllBytes(W.resolve("r" + release + "-" + Math.abs(body.hashCode())).resolve("A.class")));
    }

    static long indy(ClassModel cm) {
        return cm.methods().stream().flatMap(m -> m.code().stream()).flatMap(c -> c.elementStream())
                .filter(e -> e instanceof InvokeDynamicInstruction).count();
    }

    public static void main(String[] args) throws Exception {
        try {
            System.out.println(model("8", "n").majorVersion() + " " + model("11", "n").majorVersion() + " " + model("17", "n").majorVersion());
            System.out.println(compiles("8", "\"x\".repeat(n)") + " " + compiles("11", "\"x\".repeat(n)") + " " + compiles("17", "java.util.List.of(n).reversed()"));
            System.out.println(indy(model("8", "\"a\" + n")) + " " + indy(model("9", "\"a\" + n")));
        } finally {
            if (Files.exists(W)) try (Stream<Path> s = Files.walk(W)) {
                for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }
}
