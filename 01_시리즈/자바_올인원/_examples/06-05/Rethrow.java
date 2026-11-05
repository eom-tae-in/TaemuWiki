/** 다시 던지기 세 가지: 그대로 / 새로 / 감싸서 — 스택 트레이스가 어떻게 달라질까 */
public class Rethrow {
    static void origin() { throw new IllegalStateException("원래 문제: 재고 부족"); }

    static void asIs() {
        try { origin(); }
        catch (IllegalStateException e) { System.out.println("  (로그만 남기고)"); throw e; }      // 같은 객체
    }
    static void fresh() {
        try { origin(); }
        catch (IllegalStateException e) { throw new IllegalStateException("주문 실패"); }       // 원인 버림!
    }
    static void wrapped() {
        try { origin(); }
        catch (IllegalStateException e) { throw new RuntimeException("주문 실패", e); }        // 원인 보존
    }

    static String top(Throwable t) {
        StackTraceElement f = t.getStackTrace()[0];
        return f.getMethodName() + ":" + f.getLineNumber();
    }
    public static void main(String[] args) {
        try { asIs(); } catch (RuntimeException e) {
            System.out.println("① 그대로 다시 던짐 → 맨 위 프레임 " + top(e) + ", 원인 " + e.getCause());
        }
        try { fresh(); } catch (RuntimeException e) {
            System.out.println("② 새로 던짐      → 맨 위 프레임 " + top(e) + ", 원인 " + e.getCause() + "   ← origin의 흔적이 사라짐");
        }
        try { wrapped(); } catch (RuntimeException e) {
            System.out.println("③ 감싸서 던짐    → 맨 위 프레임 " + top(e) + ", 원인의 맨 위 " + top(e.getCause()));
        }
        try { throw null; }                                              // null을 던지면?
        catch (NullPointerException e) { System.out.println("④ throw null → " + e.getClass().getSimpleName()); }
    }
}
