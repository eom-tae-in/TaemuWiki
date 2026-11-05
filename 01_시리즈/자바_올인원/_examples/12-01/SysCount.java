import java.io.*;

/** strace로 시스템 콜 횟수를 세기 위한 작은 프로그램 — 읽는 방식 하나만 실행해요. 사용법: java SysCount raw|buffered|bulk|all 파일 */
public class SysCount {
    public static void main(String[] args) throws IOException {
        String mode = args[0];
        File f = new File(args[1]);
        long sum = 0;
        switch (mode) {
            case "raw" -> { try (InputStream in = new FileInputStream(f)) { int b; while ((b = in.read()) != -1) sum += b; } }
            case "buffered" -> { try (InputStream in = new BufferedInputStream(new FileInputStream(f))) { int b; while ((b = in.read()) != -1) sum += b; } }
            case "bulk" -> { try (InputStream in = new FileInputStream(f)) { byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) != -1) for (int i = 0; i < n; i++) sum += buf[i] & 0xFF; } }
            case "all" -> { try (InputStream in = new FileInputStream(f)) { for (byte x : in.readAllBytes()) sum += x & 0xFF; } }
            default -> throw new IllegalArgumentException(mode);
        }
        System.out.println(mode + " sum=" + sum);
    }
}
