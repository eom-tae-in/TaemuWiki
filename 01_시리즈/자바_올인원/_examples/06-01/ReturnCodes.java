import java.io.*;
import java.nio.file.*;

/** 리턴 코드 방식 vs 예외 방식: 같은 JDK 안의 두 시대 */
public class ReturnCodes {

    // ① C 스타일: 실패를 "특별한 값"으로 알리기 → 정상 값과 섞임
    static int parseOrMinusOne(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("① parseOrMinusOne(\"42\")  = " + parseOrMinusOne("42"));
        System.out.println("① parseOrMinusOne(\"abc\") = " + parseOrMinusOne("abc") + "   ← 실패");
        System.out.println("① parseOrMinusOne(\"-1\")  = " + parseOrMinusOne("-1") + "   ← 성공인데 구별 불가!");

        // ② JDK 1.0의 java.io.File: 실패를 boolean으로 → 이유를 모름, 무시해도 컴파일됨
        File ghost = new File("no-such-file.txt");
        boolean ok = ghost.delete();
        System.out.println("② File.delete() → " + ok + "   (왜 실패했는지는 알 수 없어요)");
        new File("ignored.txt").delete();                // 반환값을 버려도 아무도 모름

        // ③ JDK 7의 java.nio.file.Files: 실패를 예외로 → 종류와 이유가 함께 옴
        try {
            Files.delete(Path.of("no-such-file.txt"));
        } catch (IOException e) {
            System.out.println("③ Files.delete() → " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        Path dir = Files.createTempDirectory("demo");
        Files.writeString(dir.resolve("a.txt"), "x");
        try {
            Files.delete(dir);
        } catch (IOException e) {
            System.out.println("③ 비어 있지 않은 폴더 → " + e.getClass().getSimpleName());
        }
        System.out.println("② 같은 폴더를 File.delete()로 → " + dir.toFile().delete() + "   (역시 이유 없음)");
        Files.delete(dir.resolve("a.txt")); Files.delete(dir);
    }
}
