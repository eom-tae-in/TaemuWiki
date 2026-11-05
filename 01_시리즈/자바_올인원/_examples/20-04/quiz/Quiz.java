import java.lang.module.*;
import java.nio.file.*;
import java.util.jar.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("auto");
        String[] files = { "guava-33.4.8-jre.jar", "commons_lang3-3.17.0.jar", "jakarta.json-api-2.1.3.jar", "my--util..lib-1.jar" };
        for (String f : files) {
            Path jar = dir.resolve(f);
            try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
                out.putNextEntry(new JarEntry("p/A.class"));
                out.closeEntry();
            }
            ModuleDescriptor d = ModuleFinder.of(jar).findAll().iterator().next().descriptor();
            System.out.println(d.name() + " " + d.rawVersion().orElse("-") + " " + d.packages());
            Files.delete(jar);
        }
        Files.delete(dir);
    }
}
