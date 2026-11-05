import java.util.*;

/** 실패 원자성: 예외가 나면 객체 상태는 호출 전과 같아야 해요 */
public class FailureAtomicity {
    static class Account {
        final String id; long balance;
        Account(String id, long balance) { this.id = id; this.balance = balance; }
        void deposit(long amount) {
            if (amount > 1_000_000) throw new IllegalArgumentException("1회 입금 한도 초과: " + amount);
            balance += amount;
        }
        public String toString() { return id + "=" + balance; }
    }

    // ❌ 상태를 바꾼 뒤에 실패할 수 있는 단계를 실행
    static void transferBad(Account from, Account to, long amount) {
        if (from.balance < amount) throw new IllegalStateException("잔액 부족");
        from.balance -= amount;          // 1단계: 이미 빼 버림
        to.deposit(amount);              // 2단계: 여기서 실패하면? → 돈이 사라짐
    }
    // ✅ 실패할 수 있는 검사를 모두 먼저, 상태 변경은 마지막에 한꺼번에
    static void transferGood(Account from, Account to, long amount) {
        if (from.balance < amount) throw new IllegalStateException("잔액 부족");
        if (amount > 1_000_000) throw new IllegalArgumentException("1회 입금 한도 초과: " + amount);
        from.balance -= amount;
        to.balance += amount;
    }

    public static void main(String[] args) {
        Account a = new Account("A", 5_000_000), b = new Account("B", 0);
        try { transferBad(a, b, 2_000_000); } catch (RuntimeException e) { System.out.println("❌ 실패: " + e.getMessage()); }
        System.out.println("   잔액: " + a + ", " + b + ", 합계 " + (a.balance + b.balance) + "  ← 200만 원 증발");

        Account c = new Account("C", 5_000_000), d = new Account("D", 0);
        try { transferGood(c, d, 2_000_000); } catch (RuntimeException e) { System.out.println("✅ 실패: " + e.getMessage()); }
        System.out.println("   잔액: " + c + ", " + d + ", 합계 " + (c.balance + d.balance) + "  ← 그대로");
    }
}
