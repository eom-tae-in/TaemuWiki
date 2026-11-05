import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * 19-04 어노테이션 프로세서와 Lombok의 원리 — 프로세서 세 개를 직접 만들어 javac에 끼워요.
 *   ① 새 파일 만들기(@GenBuilder → PointBuilder.java, 라운드)  ② 검사해서 컴파일 오류 내기(@Immutable)
 *   ③ 컴파일 중인 코드의 구문 트리 고치기(@Traced — Lombok 방식, javac 내부 API 필요)  ④ 프로세서가 붙은 컴파일의 비용
 *   javac -d out ProcLab.java && java -Dstdout.encoding=UTF-8 -cp out ProcLab
 * 프로세서·예제 소스는 이 파일 안의 문자열로 들어 있고, 실행하면 임시 폴더에 풀어 javac로 컴파일해요.
 */
public class ProcLab {
    static final String JAVAC = Path.of(System.getProperty("java.home"), "bin", "javac").toString();
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final String[] INTERNAL = { "--add-exports", "jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED", "--add-exports", "jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED",
            "--add-exports", "jdk.compiler/com.sun.tools.javac.processing=ALL-UNNAMED" };

    static final String ANNOTATIONS = """
            package lab;
            import java.lang.annotation.*;
            public class Annotations {
                @Retention(RetentionPolicy.SOURCE) @Target(ElementType.TYPE) public @interface GenBuilder {}
                @Retention(RetentionPolicy.SOURCE) @Target(ElementType.TYPE) public @interface Immutable {}
                @Retention(RetentionPolicy.SOURCE) @Target(ElementType.METHOD) public @interface Traced {}
            }
            """;
    static final String BUILDER_PROCESSOR = """
            package lab;
            import java.io.*;
            import java.util.*;
            import javax.annotation.processing.*;
            import javax.lang.model.SourceVersion;
            import javax.lang.model.element.*;
            import javax.tools.Diagnostic;
            @SupportedAnnotationTypes("lab.Annotations.GenBuilder")
            public class BuilderProcessor extends AbstractProcessor {
                int round = 0;
                @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }
                @Override public boolean process(Set<? extends TypeElement> annos, RoundEnvironment env) {
                    round++;
                    var targets = env.getElementsAnnotatedWith(Annotations.GenBuilder.class);
                    processingEnv.getMessager().printMessage(Diagnostic.Kind.NOTE, "[BuilderProcessor] 라운드 " + round + " · 대상 " + targets.stream().map(e -> e.getSimpleName().toString()).toList()
                            + " · 이번 라운드의 루트 " + env.getRootElements().stream().map(e -> e.getSimpleName().toString()).sorted().toList() + " · 마지막? " + env.processingOver());
                    for (Element e : targets) {
                        TypeElement rec = (TypeElement) e;
                        String pkg = processingEnv.getElementUtils().getPackageOf(rec).getQualifiedName().toString();
                        String name = rec.getSimpleName() + "Builder";
                        List<? extends RecordComponentElement> comps = rec.getRecordComponents();
                        StringBuilder src = new StringBuilder("package " + pkg + ";\\n// 자동 생성: BuilderProcessor\\npublic final class " + name + " {\\n");
                        for (var c : comps) src.append("    private " + c.asType() + " " + c.getSimpleName() + ";\\n");
                        for (var c : comps) src.append("    public " + name + " " + c.getSimpleName() + "(" + c.asType() + " v) { this." + c.getSimpleName() + " = v; return this; }\\n");
                        src.append("    public " + rec.getSimpleName() + " build() { return new " + rec.getSimpleName() + "(" + String.join(", ", comps.stream().map(c -> c.getSimpleName().toString()).toList()) + "); }\\n}\\n");
                        try (Writer w = processingEnv.getFiler().createSourceFile(pkg + "." + name, rec).openWriter()) { w.write(src.toString()); }
                        catch (IOException ex) { processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, ex.toString(), rec); }
                    }
                    return true;
                }
            }
            """;
    static final String IMMUTABLE_CHECKER = """
            package lab;
            import java.util.*;
            import javax.annotation.processing.*;
            import javax.lang.model.SourceVersion;
            import javax.lang.model.element.*;
            import javax.tools.Diagnostic;
            @SupportedAnnotationTypes("lab.Annotations.Immutable")
            public class ImmutableChecker extends AbstractProcessor {
                @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }
                @Override public boolean process(Set<? extends TypeElement> annos, RoundEnvironment env) {
                    for (Element type : env.getElementsAnnotatedWith(Annotations.Immutable.class))
                        for (Element f : type.getEnclosedElements())
                            if (f.getKind() == ElementKind.FIELD && !f.getModifiers().contains(Modifier.FINAL))
                                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "@Immutable인 " + type.getSimpleName() + "의 필드 '" + f.getSimpleName() + "'은 final이어야 해요", f);
                    return true;
                }
            }
            """;
    static final String TRACE_INJECTOR = """
            package lab;
            import java.util.*;
            import javax.annotation.processing.*;
            import javax.lang.model.SourceVersion;
            import javax.lang.model.element.*;
            import com.sun.source.util.Trees;
            import com.sun.tools.javac.processing.JavacProcessingEnvironment;
            import com.sun.tools.javac.tree.JCTree;
            import com.sun.tools.javac.tree.TreeMaker;
            import com.sun.tools.javac.util.Names;
            @SupportedAnnotationTypes("lab.Annotations.Traced")
            public class TraceInjector extends AbstractProcessor {
                @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }
                @Override public boolean process(Set<? extends TypeElement> annos, RoundEnvironment env) {
                    Trees trees = Trees.instance(processingEnv);                                   // 공개 API (com.sun.source)
                    var ctx = ((JavacProcessingEnvironment) processingEnv).getContext();             // ← 여기부터 javac 내부
                    TreeMaker make = TreeMaker.instance(ctx);
                    Names names = Names.instance(ctx);
                    for (Element m : env.getElementsAnnotatedWith(Annotations.Traced.class)) {
                        JCTree.JCMethodDecl method = (JCTree.JCMethodDecl) trees.getTree(m);         // 컴파일 중인 메서드의 구문 트리
                        make.at(method.body.pos);
                        JCTree.JCExpression println = make.Select(make.Select(make.Ident(names.fromString("System")), names.fromString("out")), names.fromString("println"));
                        JCTree.JCStatement log = make.Exec(make.Apply(com.sun.tools.javac.util.List.nil(), println,
                                com.sun.tools.javac.util.List.of(make.Literal("→ " + m.getSimpleName() + " 들어감"))));
                        method.body.stats = method.body.stats.prepend(log);                             // 몸통 맨 앞에 문장 끼워 넣기
                    }
                    return true;
                }
            }
            """;
    static final String GOOD_APP = """
            package app;
            import lab.Annotations.*;
            @GenBuilder record Point(int x, int y) {}
            @Immutable final class Money { final long amount; final String currency; Money(long a, String c) { amount = a; currency = c; } }
            public class App {
                @Traced static int add(int a, int b) { return a + b; }
                public static void main(String[] args) {
                    Point p = new PointBuilder().x(1).y(2).build();          // PointBuilder는 소스에 없음 — 프로세서가 만듦
                    System.out.println(p);
                    System.out.println(add(2, 3));
                }
            }
            """;
    static final String BAD_APP = """
            package app;
            import lab.Annotations.*;
            @Immutable class Account {
                final String id;
                long balance;
                String owner;
                Account(String id) { this.id = id; }
            }
            """;

    record Run(int exit, List<String> out, long ms) {}
    static Run run(List<String> cmd) throws Exception {
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        return new Run(p.waitFor(), out, (System.nanoTime() - t) / 1_000_000);
    }
    static List<String> cmd(String... a) {
        List<String> c = new ArrayList<>(List.of(a));
        if (a[0].equals(JAVAC)) c.addAll(1, List.of("-J-Dstdout.encoding=UTF-8", "-J-Dstderr.encoding=UTF-8"));   // 한글 진단 메시지
        if (a[0].equals(JAVA)) c.add(1, "-Dstdout.encoding=UTF-8");
        return c;
    }

    public static void main(String[] a) throws Exception {
        Path dir = Files.createTempDirectory("proclab");
        Path src = dir.resolve("src"), procOut = dir.resolve("proc"), appOut = dir.resolve("app"), gen = dir.resolve("gen");
        for (Path p : List.of(src.resolve("lab"), src.resolve("app"), procOut, appOut, gen)) Files.createDirectories(p);
        Files.writeString(src.resolve("lab/Annotations.java"), ANNOTATIONS);
        Files.writeString(src.resolve("lab/BuilderProcessor.java"), BUILDER_PROCESSOR);
        Files.writeString(src.resolve("lab/ImmutableChecker.java"), IMMUTABLE_CHECKER);
        Files.writeString(src.resolve("lab/TraceInjector.java"), TRACE_INJECTOR);
        Files.writeString(src.resolve("app/App.java"), GOOD_APP);

        System.out.println("⓪ 프로세서 컴파일 — TraceInjector는 javac 내부 패키지를 씀");
        List<String> c0 = cmd(JAVAC, "-d", procOut.toString());
        c0.addAll(List.of(src.resolve("lab/Annotations.java").toString(), src.resolve("lab/BuilderProcessor.java").toString(), src.resolve("lab/ImmutableChecker.java").toString(), src.resolve("lab/TraceInjector.java").toString()));
        Run r0 = run(c0);
        System.out.println("   --add-exports 없이: 종료 " + r0.exit() + " · " + r0.out().stream().filter(l -> l.contains("error")).findFirst().orElse("").replace(src.toString(), "src"));
        c0.addAll(1, List.of(INTERNAL));
        Run r1 = run(c0);
        System.out.println("   --add-exports 붙여서: 종료 " + r1.exit() + " " + r1.out().stream().filter(l -> l.contains("warning") || l.contains("error")).limit(2).toList());

        System.out.println("\n① @GenBuilder — 새 소스 파일 만들기와 라운드");
        List<String> c1 = cmd(JAVAC, "-processorpath", procOut.toString(), "-cp", procOut.toString(), "-processor", "lab.BuilderProcessor,lab.ImmutableChecker", "-s", gen.toString(), "-d", appOut.toString(),
                "-XprintRounds", src.resolve("app/App.java").toString());
        // App의 @Traced는 이번엔 처리하지 않음(③에서)
        Run g = run(c1);
        System.out.println("   javac 종료 " + g.exit() + " (" + g.ms() + " ms)");
        g.out().stream().filter(l -> l.contains("BuilderProcessor]") || l.startsWith("Round") || l.contains("input files")).forEach(l -> System.out.println("     " + l.replace(src.toString(), "src").replace(gen.toString(), "gen")));
        try (Stream<Path> s = Files.walk(gen)) { s.filter(Files::isRegularFile).forEach(p -> { System.out.println("   생성된 파일 " + gen.relativize(p) + ":"); try { Files.readAllLines(p).forEach(l -> System.out.println("     | " + l)); } catch (IOException e) { } }); }
        Run app1 = run(cmd(JAVA, "-cp", appOut + File.pathSeparator + procOut, "app.App"));
        System.out.println("   실행 → " + app1.out());

        System.out.println("\n② @Immutable — 규칙을 어기면 컴파일 오류");
        Files.writeString(src.resolve("app/Account.java"), BAD_APP);
        Run bad = run(cmd(JAVAC, "-processorpath", procOut.toString(), "-cp", procOut.toString(), "-processor", "lab.ImmutableChecker", "-d", appOut.toString(), src.resolve("app/Account.java").toString()));
        System.out.println("   javac 종료 " + bad.exit());
        bad.out().forEach(l -> System.out.println("     " + l.replace(src.toString(), "src")));
        Files.delete(src.resolve("app/Account.java"));

        System.out.println("\n③ @Traced — 컴파일 중인 코드의 구문 트리를 고치기 (Lombok 방식)");
        List<String> c3 = cmd(JAVAC, "-processorpath", procOut.toString(), "-cp", procOut.toString(), "-processor", "lab.BuilderProcessor,lab.TraceInjector", "-s", gen.toString(), "-d", appOut.toString(), src.resolve("app/App.java").toString());
        Run t1 = run(c3);
        System.out.println("   javac(옵션 없이) 종료 " + t1.exit() + " · " + t1.out().stream().filter(l -> l.contains("IllegalAccessError") || l.contains("error")).findFirst().orElse("(오류 없음)").replaceAll("\\s+", " "));
        List<String> c3b = cmd(JAVAC);                                        // javac를 띄우는 JVM에 내부 패키지를 열어 줌
        for (int i = 0; i < INTERNAL.length; i += 2) c3b.add("-J" + INTERNAL[i] + "=" + INTERNAL[i + 1]);
        c3b.addAll(c3.subList(3, c3.size()));
        Run t2 = run(c3b);
        System.out.println("   javac -J--add-exports=jdk.compiler/… 종료 " + t2.exit() + " " + t2.out().stream().filter(l -> !l.isBlank()).limit(2).toList());
        Run app3 = run(cmd(JAVA, "-cp", appOut + File.pathSeparator + procOut, "app.App"));
        System.out.println("   실행 → " + app3.out() + "   ← 소스에 없는 println이 들어감");
        Run jp = run(cmd(Path.of(System.getProperty("java.home"), "bin", "javap").toString(), "-c", "-cp", appOut.toString(), "app.App"));
        int s = jp.out().indexOf(jp.out().stream().filter(l -> l.contains("static int add")).findFirst().orElse(""));
        jp.out().subList(s, Math.min(s + 9, jp.out().size())).forEach(l -> System.out.println("     " + l));

        System.out.println("\n④ 클래스 경로의 프로세서는 저절로 돌까? (JDK 23부터 기본 꺼짐)");
        Files.createDirectories(procOut.resolve("META-INF/services"));
        Files.writeString(procOut.resolve("META-INF/services/javax.annotation.processing.Processor"), "lab.BuilderProcessor\n");
        Path out4 = Files.createDirectories(dir.resolve("app4"));
        Run imp = run(cmd(JAVAC, "-cp", procOut.toString(), "-s", gen.toString(), "-d", out4.toString(), src.resolve("app/App.java").toString()));
        System.out.println("   javac -cp proc App.java → 종료 " + imp.exit() + " · " + imp.out().stream().filter(l -> l.contains("error") || l.contains("Note")).findFirst().orElse("").replace(src.toString(), "src").trim());
        Run full = run(cmd(JAVAC, "-proc:full", "-cp", procOut.toString(), "-s", gen.toString(), "-d", out4.toString(), src.resolve("app/App.java").toString()));
        System.out.println("   javac -proc:full -cp proc App.java → 종료 " + full.exit() + " · " + full.out().stream().filter(l -> l.contains("BuilderProcessor")).count() + "번 라운드 메시지");

        System.out.println("\n⑤ 프로세서가 붙은 컴파일의 비용 (같은 App.java, 세 번 중 가장 빠른 것)");
        long plain = Long.MAX_VALUE, withProc = Long.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            Files.writeString(src.resolve("app/PointBuilder.java"), "package app; public final class PointBuilder { int x, y; public PointBuilder x(int v) { x = v; return this; } public PointBuilder y(int v) { y = v; return this; } public Point build() { return new Point(x, y); } }");
            plain = Math.min(plain, run(cmd(JAVAC, "-proc:none", "-cp", procOut.toString(), "-d", appOut.toString(), src.resolve("app/App.java").toString(), src.resolve("app/PointBuilder.java").toString())).ms());
            Files.delete(src.resolve("app/PointBuilder.java"));
            withProc = Math.min(withProc, run(c3b).ms());
        }
        System.out.printf("   -proc:none(손으로 쓴 PointBuilder) %d ms · 프로세서 셋 %d ms%n", plain, withProc);
        try (Stream<Path> w = Files.walk(dir)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    }
}
