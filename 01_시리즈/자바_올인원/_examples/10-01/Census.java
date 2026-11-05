import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** java.util·java.util.concurrent의 공개 구현 클래스 중 Collection/Map 구현체 세어 보기 (jrt 파일 시스템) */
public class Census {
    public static void main(String[] args) throws Exception {
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        for (String pkg : List.of("java/util", "java/util/concurrent")) {
            List<String> cols = new ArrayList<>(), maps = new ArrayList<>();
            try (Stream<Path> s = Files.list(jrt.getPath("modules", "java.base", pkg))) {
                for (Path p : (Iterable<Path>) s::iterator) {
                    String f = p.getFileName().toString();
                    if (!f.endsWith(".class") || f.contains("$")) continue;
                    Class<?> c = Class.forName(pkg.replace('/', '.') + "." + f.replace(".class", ""), false, null);
                    int m = c.getModifiers();
                    if (!Modifier.isPublic(m) || Modifier.isAbstract(m) || c.isInterface()) continue;
                    if (Collection.class.isAssignableFrom(c)) cols.add(c.getSimpleName());
                    if (Map.class.isAssignableFrom(c)) maps.add(c.getSimpleName());
                }
            }
            Collections.sort(cols); Collections.sort(maps);
            System.out.println(pkg + " — Collection 구현 " + cols.size() + "개 " + cols);
            System.out.println(pkg + " — Map 구현 " + maps.size() + "개 " + maps);
        }
    }
}
