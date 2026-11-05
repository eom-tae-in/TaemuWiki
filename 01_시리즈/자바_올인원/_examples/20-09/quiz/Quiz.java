import javax.tools.*;
import java.nio.file.*;
import java.util.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("q");
        Path src = Files.writeString(dir.resolve("T.java"), "class T { Object r = java.io.Reader.of(\"a\"); }");
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        StringBuilder sb = new StringBuilder();
        for (String rel : List.of("17", "21", "24", "25", "")) {
            Path out = Files.createDirectories(dir.resolve("o" + rel));
            List<String> opts = new ArrayList<>(List.of("-d", out.toString(), "-XDrawDiagnostics", "-nowarn"));
            if (!rel.isEmpty()) opts.addAll(List.of("--release", rel));
            boolean ok = javac.getTask(null, null, d -> {}, opts, null,
                    javac.getStandardFileManager(null, null, null).getJavaFileObjects(src)).call();
            String major = "-";
            if (ok) { byte[] b = Files.readAllBytes(out.resolve("T.class")); major = String.valueOf(((b[6] & 0xff) << 8) | (b[7] & 0xff)); }
            sb.append(rel.isEmpty() ? "기본" : rel).append(':').append(ok ? major : "X").append(' ');
        }
        System.out.println(sb.toString().strip());
        try (var s = Files.walk(dir)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    }
}
