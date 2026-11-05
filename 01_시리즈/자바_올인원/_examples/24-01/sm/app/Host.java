import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** 호스트 앱(모든 권한) — lib/와 plugin/을 각자의 클래스 로더로 올려 플러그인을 실행해요. JDK 21에서 -Djava.security.manager=allow로 띄워요. */
public class Host {
    public static void main(String[] args) throws Exception {
        Path base = Path.of(args[0]), secret = base.resolve("secret.txt");
        URLClassLoader lib = new URLClassLoader(new URL[] { base.resolve("lib/").toUri().toURL() }, Host.class.getClassLoader());
        URLClassLoader plugin = new URLClassLoader(new URL[] { base.resolve("plugin/").toUri().toURL() }, lib);
        System.out.println("  호스트: SecurityManager = " + (System.getSecurityManager() == null ? "없음" : System.getSecurityManager().getClass().getName()));
        if (System.getSecurityManager() != null)
            for (Class<?> c : new Class<?>[] { Host.class, lib.loadClass("TrustedLib"), plugin.loadClass("Plugin") })
                System.out.printf("  %-11s 코드 출처 %-8s 정책이 준 권한: %s%n", c.getSimpleName(), base.relativize(Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI())) + "/", describe(base, c));
        System.out.println("  호스트가 직접 비밀 파일 읽기 → " + Files.readString(secret).trim());
        Object p = plugin.loadClass("Plugin").getConstructor(Path.class).newInstance(secret);
        ((Runnable) p).run();

        int n = 200_000;
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) System.getProperty("user.home");
        System.out.printf("  System.getProperty(\"user.home\") 20만 번: %.1f ms%n", (System.nanoTime() - t) / 1e6);
    }

    static String describe(Path base, Class<?> c) {
        List<String> out = new ArrayList<>();
        int others = 0;
        var perms = Policy.getPolicy().getPermissions(c.getProtectionDomain()).elements();
        while (perms.hasMoreElements()) {
            Permission x = perms.nextElement();
            if (x instanceof AllPermission) return "AllPermission(모든 권한)";
            String name = x.getName().replace("#plus", "");                       // JDK 내부 표기 정리
            if (x instanceof java.io.FilePermission) out.add(name.endsWith("-") ? "자기 폴더 읽기" : Path.of(name).getFileName() + " 읽기");
            else others++;
        }
        out.add("그 밖에 기본 정책(java.policy)의 권한 " + others + "개(java.version 읽기 등)");
        return String.join(", ", out);
    }
}
