/** 06-03의 함정(정리 중 예외가 원래 예외를 지움)을 try-with-resources는 어떻게 해결하나 */
public class Compare {
    static class Conn implements AutoCloseable {
        public void close() { throw new IllegalStateException("연결 닫기 실패"); }
    }
    static void oldStyle() {
        Conn c = new Conn();
        try { throw new RuntimeException("결제 실패: PG 시간 초과"); }
        finally { c.close(); }
    }
    static void newStyle() {
        try (Conn c = new Conn()) { throw new RuntimeException("결제 실패: PG 시간 초과"); }
    }
    public static void main(String[] args) {
        try { oldStyle(); } catch (RuntimeException e) { System.out.println("try-finally        → 잡힌 예외: " + e.getMessage() + " / 억제: " + e.getSuppressed().length); }
        try { newStyle(); } catch (RuntimeException e) {
            System.out.println("try-with-resources → 잡힌 예외: " + e.getMessage() + " / 억제: " + e.getSuppressed()[0].getMessage());
            System.out.println("--- printStackTrace ---");
            e.printStackTrace(System.out);
        }
    }
}
