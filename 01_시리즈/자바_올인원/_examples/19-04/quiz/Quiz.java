import java.io.Writer;
import java.net.URI;
import java.nio.file.Files;
import java.util.*;
import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.*;

public class Quiz {
    @SupportedAnnotationTypes("*")
    static class Counter extends AbstractProcessor {
        final List<String> log = new ArrayList<>();
        @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }
        @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment env) {
            log.add(env.getRootElements().size() + (env.processingOver() ? "!" : ""));
            if (env.getRootElements().stream().anyMatch(e -> e.getSimpleName().contentEquals("A"))) {
                try (Writer w = processingEnv.getFiler().createSourceFile("B").openWriter()) { w.write("class B { A a; }"); }
                catch (Exception e) { throw new RuntimeException(e); }
            }
            return false;
        }
    }

    public static void main(String[] args) throws Exception {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        JavaFileObject src = new SimpleJavaFileObject(URI.create("string:///A.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignore) { return "class A {} class A2 {}"; }
        };
        StandardJavaFileManager fm = javac.getStandardFileManager(null, null, null);
        var out = Files.createTempDirectory("quiz").toFile();
        fm.setLocation(StandardLocation.CLASS_OUTPUT, List.of(out));
        fm.setLocation(StandardLocation.SOURCE_OUTPUT, List.of(out));
        Counter counter = new Counter();
        JavaCompiler.CompilationTask task = javac.getTask(null, fm, null, null, null, List.of(src));
        task.setProcessors(List.of(counter));
        System.out.println(task.call() + " " + counter.log);
    }
}
