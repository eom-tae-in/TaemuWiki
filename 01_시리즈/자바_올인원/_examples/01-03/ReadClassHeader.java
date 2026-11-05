import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;

/**
 * 01-03 실습 2 — .class 파일 앞 8바이트를 직접 읽어서 해석하기
 * 01-01의 Add.class로 해 봐요.
 *
 *   cd ../01-01 && javac Add.java && cd ../01-03
 *   java ReadClassHeader.java ../01-01/Add.class
 */
public class ReadClassHeader {
    public static void main(String[] args) throws Exception {
        Path path = Path.of(args.length > 0 ? args[0] : "../01-01/Add.class");
        byte[] all = Files.readAllBytes(path);
        System.out.println("파일 크기: " + all.length + "바이트");
        System.out.println("앞 8바이트: " + HexFormat.ofDelimiter(" ").formatHex(all, 0, 8));

        // 매직 넘버: 4바이트를 하나의 int로 (큰 자리부터 = 빅 엔디언)
        int magic = ((all[0] & 0xFF) << 24) | ((all[1] & 0xFF) << 16) | ((all[2] & 0xFF) << 8) | (all[3] & 0xFF);
        System.out.printf("매직 넘버: 0x%08X%n", magic);

        // 주 버전: 7번째·8번째 바이트
        int major = ((all[6] & 0xFF) << 8) | (all[7] & 0xFF);
        System.out.println("주(major) 버전: " + major + " → 자바 " + (major - 44) + "  (자바 5 이상은 버전 = major - 44)");

        // & 0xFF를 빼먹으면? (흔한 버그)
        int wrong = (all[0] << 24) | (all[1] << 16) | (all[2] << 8) | all[3];
        System.out.printf("& 0xFF 없이 합치면: 0x%08X  ← 틀렸어요%n", wrong);
    }
}
