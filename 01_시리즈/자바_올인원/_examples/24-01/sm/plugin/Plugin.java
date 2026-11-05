import java.nio.file.*;

/** 믿을 수 없는 플러그인: 정책 파일에 아무 권한도 없어요. */
public class Plugin implements Runnable {
    private final Path secret;
    public Plugin(Path secret) { this.secret = secret; }

    @Override public void run() {
        attempt("직접 파일 읽기", () -> Files.readString(secret).trim());
        attempt("TrustedLib.readSecret 거쳐 읽기", () -> TrustedLib.readSecret(secret));
        attempt("TrustedLib.readSecretPrivileged 거쳐 읽기", () -> TrustedLib.readSecretPrivileged(secret));
        attempt("System.getProperty(\"user.home\")", () -> System.getProperty("user.home"));
        if (System.getSecurityManager() != null) attempt("System.exit(0)", () -> { System.exit(0); return "종료?"; });
        else System.out.printf("  플러그인: %-42s → (SecurityManager가 없으면 정말 JVM이 끝나서 생략)%n", "System.exit(0)");
    }

    interface Action { String run() throws Exception; }

    static void attempt(String what, Action a) {
        try { System.out.printf("  플러그인: %-42s → 허용: %s%n", what, a.run()); }
        catch (Exception e) { System.out.printf("  플러그인: %-42s → 거부: %s%n", what, e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }
}
