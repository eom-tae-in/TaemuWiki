import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 04-08 실습 — 캡슐화: private만으로는 부족하다
 *   java Encapsulation.java
 */
public class Encapsulation {
    // ❌ getter/setter만 붙인 "가짜 캡슐화"
    static class LeakyAccount {
        private long balance;
        private final List<String> history = new ArrayList<>();
        public long getBalance() { return balance; }
        public void setBalance(long balance) { this.balance = balance; }   // 아무 값이나!
        public List<String> getHistory() { return history; }                // 내부 리스트를 그대로!
    }

    // ✅ 규칙을 가진 객체: 상태를 바꾸는 "행동"만 공개
    static class Account {
        private long balance;
        private final List<String> history = new ArrayList<>();
        public void deposit(long amount) {
            if (amount <= 0) throw new IllegalArgumentException("입금액은 양수: " + amount);
            balance += amount;
            history.add("입금 " + amount);
        }
        public void withdraw(long amount) {
            if (amount > balance) throw new IllegalStateException("잔액 부족: " + balance + " < " + amount);
            balance -= amount;
            history.add("출금 " + amount);
        }
        public long balance() { return balance; }
        public List<String> history() { return Collections.unmodifiableList(history); }   // 읽기 전용 창
    }

    public static void main(String[] args) throws Exception {
        LeakyAccount leaky = new LeakyAccount();
        leaky.setBalance(-1_000_000);                 // 규칙 우회
        leaky.getHistory().add("조작된 기록");          // 내부 리스트 직접 수정
        System.out.println("Leaky: 잔액 " + leaky.getBalance() + ", 기록 " + leaky.getHistory());

        Account acc = new Account();
        acc.deposit(10_000);
        try { acc.withdraw(50_000); } catch (IllegalStateException e) { System.out.println("Account: " + e.getMessage()); }
        try { acc.history().add("조작"); } catch (UnsupportedOperationException e) { System.out.println("Account: 기록 수정 시도 → " + e); }
        System.out.println("Account: 잔액 " + acc.balance() + ", 기록 " + acc.history());

        // 리플렉션: 내 클래스의 private은 열 수 있지만…
        Field f = Account.class.getDeclaredField("balance");
        f.setAccessible(true);
        f.setLong(acc, 999_999_999L);
        System.out.println("리플렉션으로 내 클래스 private 수정 → 잔액 " + acc.balance());
        // …JDK 내부(java.base)의 private은 JDK 16+부터 막혀 있음
        try {
            Field v = String.class.getDeclaredField("value");
            v.setAccessible(true);
        } catch (RuntimeException e) {
            System.out.println("String.value 열기 → " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
