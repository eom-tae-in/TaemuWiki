import java.sql.*;
import java.util.*;

/** 계층마다 예외를 번역하며 원인을 연결하기 → Caused by 사슬 */
public class Chain {
    // ── 도메인 예외 계층 ────────────────────────────────────────────
    static class OrderException extends RuntimeException {
        private final String code;                                    // 기계가 읽을 오류 코드
        OrderException(String code, String message, Throwable cause) { super(message, cause); this.code = code; }
        String code() { return code; }
    }
    static class OrderLookupException extends OrderException {
        OrderLookupException(long orderId, Throwable cause) {
            super("ORDER_LOOKUP_FAILED", "주문 " + orderId + " 조회 실패", cause);
        }
    }
    static class OutOfStockException extends OrderException {
        final long productId; final int requested, available;           // 구조화된 정보
        OutOfStockException(long productId, int requested, int available) {
            super("OUT_OF_STOCK", "상품 " + productId + " 재고 부족: 요청 " + requested + ", 남음 " + available, null);
            this.productId = productId; this.requested = requested; this.available = available;
        }
    }
    // 저장소 계층의 예외 (스프링의 DataAccessException 같은 역할)
    static class DataAccessFailure extends RuntimeException {
        DataAccessFailure(String message, Throwable cause) { super(message, cause); }
    }

    // ── 계층들 ─────────────────────────────────────────────────────
    static void jdbc(long id) throws SQLException {                       // 가장 아래: JDBC
        throw new SQLTransientConnectionException("Connection refused: db-01:5432");
    }
    static Map<String, Object> repository(long id) {                     // 저장소: SQLException → DataAccessFailure
        try { jdbc(id); return Map.of(); }
        catch (SQLException e) { throw new DataAccessFailure("SELECT orders WHERE id=" + id + " 실패", e); }
    }
    static Map<String, Object> service(long id) {                        // 서비스: → OrderLookupException
        try { return repository(id); }
        catch (DataAccessFailure e) { throw new OrderLookupException(id, e); }
    }

    static Throwable rootCause(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) cur = cur.getCause();
        return cur;
    }

    public static void main(String[] args) {
        try { service(42); }
        catch (OrderException e) {
            System.out.println("코드: " + e.code() + " / 메시지: " + e.getMessage());
            System.out.println("근본 원인: " + rootCause(e));
            System.out.println("--- printStackTrace ---");
            e.printStackTrace(System.out);
        }
        var oos = new OutOfStockException(7, 3, 1);
        System.out.println("\n구조화된 필드: productId=" + oos.productId + ", requested=" + oos.requested + ", available=" + oos.available);
        System.out.println("원인만 받는 생성자의 메시지: " + new RuntimeException(new java.io.IOException("디스크 가득 참")).getMessage());
    }
}
