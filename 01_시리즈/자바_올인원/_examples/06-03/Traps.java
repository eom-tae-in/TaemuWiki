import java.util.*;

/** finally의 함정들 */
public class Traps {
    // ① finally의 return이 try의 return을 덮어써요
    @SuppressWarnings("finally")
    static String overrideReturn() {
        try { return "try"; }
        finally { return "finally"; }
    }

    // ② finally의 return이 예외를 삼켜요
    @SuppressWarnings("finally")
    static String swallow() {
        try { throw new IllegalStateException("중요한 오류"); }
        finally { return "아무 일 없었던 척"; }
    }

    // ③ return할 값은 finally 전에 이미 정해져요 (기본형·참조 모두 "값"이 복사됨)
    static int primitiveValue() {
        int x = 1;
        try { return x; }
        finally { x = 2; }
    }
    static List<String> referenceValue() {
        List<String> list = new ArrayList<>(List.of("a"));
        try { return list; }
        finally { list.add("finally에서 추가"); }   // 같은 객체를 고치면 보여요
    }

    // ④ finally에서 난 예외가 원래 예외를 덮어써요
    static void lostException() {
        try { throw new IllegalStateException("원래 예외: 결제 실패"); }
        finally { throw new RuntimeException("정리 중 예외: 연결 닫기 실패"); }
    }

    public static void main(String[] args) {
        System.out.println("① " + overrideReturn());
        System.out.println("② " + swallow() + "   ← 예외가 사라졌어요");
        System.out.println("③ " + primitiveValue() + " / " + referenceValue());
        try { lostException(); }
        catch (RuntimeException e) {
            System.out.println("④ 잡힌 예외: " + e.getMessage() + ", 억제된 예외 수: " + e.getSuppressed().length + "   ← 원래 예외는 흔적도 없음");
        }
        // ⑤ System.exit은 finally를 건너뛰어요
        try { System.out.println("⑤ exit 직전"); System.exit(0); }
        finally { System.out.println("⑤ 이 줄은 안 나와요"); }
    }
}
