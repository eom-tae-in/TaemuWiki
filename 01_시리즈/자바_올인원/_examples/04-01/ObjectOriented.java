/**
 * 04-01 실습 — 객체지향 방식: 데이터와 그 데이터를 지키는 규칙을 한 몸에
 *   java ObjectOriented.java
 */
public class ObjectOriented {
    static class Account {
        private long balance;                          // 밖에서 직접 못 건드림

        void deposit(long amount) {
            if (amount <= 0) throw new IllegalArgumentException("입금액은 양수여야 해요: " + amount);
            balance += amount;
        }
        void withdraw(long amount) {
            if (amount <= 0) throw new IllegalArgumentException("출금액은 양수여야 해요: " + amount);
            if (balance < amount) throw new IllegalStateException("잔액 부족: " + balance + " < " + amount);
            balance -= amount;
        }
        long balance() { return balance; }
    }

    public static void main(String[] args) {
        Account acc = new Account();
        acc.deposit(10_000);
        acc.withdraw(3_000);
        System.out.println("정상 흐름: " + acc.balance());
        try {
            acc.withdraw(50_000);                      // 규칙은 객체가 지켜요
        } catch (IllegalStateException e) {
            System.out.println("거절: " + e.getMessage());
        }
        try {
            acc.deposit(-1_000);
        } catch (IllegalArgumentException e) {
            System.out.println("거절: " + e.getMessage());
        }
        // acc.balance -= 50_000;                      // ❌ 컴파일 오류(private) — 같은 파일의 바깥 클래스라면 가능하니 주의(04-08)
        System.out.println("잔액은 여전히: " + acc.balance());
    }
}
