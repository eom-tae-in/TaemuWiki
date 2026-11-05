package mini;

import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** SpringApplication.run을 흉내 낸 시작점: 설정 읽기 → 컨테이너 만들기 → CommandLineRunner 실행. */
public final class Boot {
    private Boot() { }

    public static Container run(Class<?> app) {
        long t0 = System.nanoTime();
        ClassLoader cl = app.getClassLoader();
        try {
            Properties props = new Properties();
            try (InputStream in = cl.getResourceAsStream("application.properties")) {
                if (in != null) props.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            }
            // classpath*:<패키지>/ 처럼, 같은 패키지를 가진 '모든' 클래스 경로 폴더를 스캔해요
            String pkg = app.getPackageName().replace('.', '/');
            List<Path> roots = new ArrayList<>();
            for (URL u : Collections.list(cl.getResources(pkg))) {
                switch (u.getProtocol()) {
                    case "file" -> roots.add(Path.of(u.toURI()));
                    case "jar" -> {                                   // jar:file:/…/app.jar!/shop → jar 안을 파일 시스템처럼
                        URI uri = URI.create(u.toString().substring(0, u.toString().indexOf("!/") + 2));
                        FileSystem fs;
                        try {
                            fs = FileSystems.newFileSystem(uri, Map.of());
                        } catch (FileSystemAlreadyExistsException e) {
                            fs = FileSystems.getFileSystem(uri);
                        }
                        roots.add(fs.getPath(pkg));
                    }
                    default -> { }
                }
            }
            Container c = Container.run(roots, app.getPackageName(), cl, props);
            System.out.printf("[boot] 클래스 파일 %d개 읽음, 후보 %d개 | 빈 %s%n", c.scannedFiles, c.candidates, c.beanNames());
            for (String r : c.conditionReport) System.out.println("[조건] " + r);
            System.out.printf("[boot] 스캔 %.1f ms · 등록(클래스 로딩·조건) %.1f ms · 생성(주입) %.1f ms · 합계 %.1f ms%n",
                    c.scanNanos / 1e6, c.registerNanos / 1e6, c.createNanos / 1e6, (System.nanoTime() - t0) / 1e6);
            for (String n : c.beanNames()) {
                // CommandLineRunner 빈을 찾아 차례로 실행
                Class<?> t = typeOf(c, n);
                if (t != null && CommandLineRunner.class.isAssignableFrom(t)) ((CommandLineRunner) c.getBean(t)).run(c);
            }
            return c;
        } catch (Container.BeanException e) {
            report();
            System.out.println("[boot] 시작 실패: " + e.getMessage());
        } catch (Throwable e) {
            report();
            System.out.println("[boot] 시작 실패: " + e);
        }
        return null;
    }

    private static void report() {
        if (Container.last != null) for (String r : Container.last.conditionReport) System.out.println("[조건] " + r);
    }

    private static Class<?> typeOf(Container c, String name) {
        return c.typeOf(name.endsWith("*") ? name.substring(0, name.length() - 1) : name);
    }
}
