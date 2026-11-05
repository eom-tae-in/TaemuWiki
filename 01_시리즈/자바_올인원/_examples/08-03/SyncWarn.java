import java.time.*;
public class SyncWarn {
    static final LocalDate LOCK = LocalDate.of(2026, 1, 1);
    public static void main(String[] args) {
        synchronized (LOCK) { System.out.println("값 기반 클래스로 synchronized"); }   // ❌
    }
}
