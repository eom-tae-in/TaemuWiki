import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** java.base 모듈 안의 Throwable 자손을 전부 세어 보기 (공개 클래스만) */
public class Census {
    public static void main(String[] args) throws Exception {
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        int err = 0, unchecked = 0, checked = 0;
        Map<String, Integer> topChecked = new TreeMap<>();
        try (Stream<Path> s = Files.walk(jrt.getPath("/modules/java.base"))) {
            for (Path p : s.filter(x -> x.toString().endsWith(".class")).toList()) {
                String name = p.toString().substring("/modules/java.base/".length()).replace('/', '.').replace(".class", "");
                if (!(name.startsWith("java.") || name.startsWith("javax."))) continue;   // 공개 API 패키지만
                Class<?> c;
                try { c = Class.forName(name, false, null); } catch (Throwable t) { continue; }
                if (!Throwable.class.isAssignableFrom(c) || !java.lang.reflect.Modifier.isPublic(c.getModifiers())) continue;
                if (Error.class.isAssignableFrom(c)) err++;
                else if (RuntimeException.class.isAssignableFrom(c)) unchecked++;
                else if (Exception.class.isAssignableFrom(c)) checked++;
            }
        }
        System.out.printf("java.base 공개 Throwable 자손: Error 계열 %d, RuntimeException 계열(unchecked) %d, 그 밖의 Exception(checked) %d%n",
                          err, unchecked, checked);
    }
}
