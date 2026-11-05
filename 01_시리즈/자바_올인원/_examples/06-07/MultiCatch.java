import java.io.*;
import java.sql.*;

/** multi-catch와 정밀한 재던지기 */
public class MultiCatch {
    static void load(int mode) throws IOException, SQLException {
        if (mode == 1) throw new FileNotFoundException("config.yml");
        if (mode == 2) throw new SQLTimeoutException("DB 응답 없음");
    }

    // ① JDK 6 스타일: 같은 처리를 catch마다 복사
    static String oldStyle(int mode) {
        try { load(mode); return "성공"; }
        catch (IOException e) { return "실패(공통 처리): " + e.getMessage(); }
        catch (SQLException e) { return "실패(공통 처리): " + e.getMessage(); }
    }

    // ② JDK 7 multi-catch: 한 번만
    static String multi(int mode) {
        try { load(mode); return "성공"; }
        catch (IOException | SQLException e) { return "실패(공통 처리): " + e.getClass().getSimpleName() + " " + e.getMessage(); }
    }

    // ③ multi-catch 변수의 정적 타입 = 공통 부모(LUB)
    static String lub(String s) {
        try { return "값 " + (100 / Integer.parseInt(s)); }
        catch (NumberFormatException | ArithmeticException e) {
            RuntimeException asParent = e;               // 둘의 공통 부모로 받을 수 있음
            return "잘못된 입력: " + asParent.getClass().getSimpleName();
        }
    }

    // ④ 정밀한 재던지기: catch (Exception e) { throw e; }인데 throws에는 실제로 날 수 있는 것만
    static void precise(int mode) throws IOException, SQLException {
        try {
            load(mode);
        } catch (Exception e) {                          // 넓게 잡아서
            System.out.println("    로그: " + e);
            throw e;                                     // 그대로 다시 던지면 컴파일러가 실제 타입을 추적
        }
    }

    public static void main(String[] args) {
        for (int m = 0; m <= 2; m++) System.out.println("①" + m + " " + oldStyle(m) + "  /  ②" + m + " " + multi(m));
        System.out.println("③ " + lub("4") + " / " + lub("x") + " / " + lub("0"));
        for (int m = 1; m <= 2; m++) {
            try { precise(m); }
            catch (IOException e) { System.out.println("④ IOException으로 잡힘: " + e.getMessage()); }
            catch (SQLException e) { System.out.println("④ SQLException으로 잡힘: " + e.getMessage()); }
        }
    }
}
