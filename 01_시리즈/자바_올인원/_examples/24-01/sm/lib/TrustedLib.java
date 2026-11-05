import java.nio.file.*;
import java.security.*;

/** 믿을 수 있는 라이브러리: 정책 파일이 이 코드 출처(lib/)에만 비밀 파일 읽기를 허락해요. */
public class TrustedLib {
    public static String readSecret(Path p) throws Exception {
        return Files.readString(p).trim();                                  // 호출한 모든 코드에 권한이 있어야 해요(스택 검사)
    }

    public static String readSecretPrivileged(Path p) throws Exception {
        try {
            return AccessController.doPrivileged((PrivilegedExceptionAction<String>) () -> Files.readString(p).trim());   // 여기서 검사를 멈춰요
        } catch (PrivilegedActionException e) {
            throw e.getException();
        }
    }
}
