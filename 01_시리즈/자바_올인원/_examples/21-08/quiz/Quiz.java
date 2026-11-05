import org.junit.*;
import org.junit.runner.*;
import org.junit.runner.notification.Failure;
import org.junit.runners.MethodSorters;

import java.util.*;

import static org.junit.Assert.*;

// 실행: java -cp "junit-4.13.2.jar:hamcrest-core-1.3.jar" Quiz.java
public class Quiz {
    static class Account {
        long balance;
        Account(long balance) { if (balance < 0) throw new IllegalArgumentException("음수 잔액"); this.balance = balance; }
        void withdraw(long amount) { balance -= amount; }                     // 버그: 잔액 부족을 검사하지 않음
    }

    @FixMethodOrder(MethodSorters.NAME_ASCENDING)
    public static class AccountTest {
        @Test(expected = IllegalArgumentException.class)
        public void a_expected속성() {
            Account acc = new Account(-1);                                     // 준비 단계에서 이미 예외
            acc.withdraw(5_000);
        }
        @Test
        public void b_assertThrows() {
            Account acc = new Account(1_000);
            assertThrows(IllegalArgumentException.class, () -> acc.withdraw(5_000));
        }
        @Test
        public void c_try_fail_catch() {
            Account acc = new Account(1_000);
            try { acc.withdraw(5_000); fail(); } catch (AssertionError | RuntimeException e) { }
        }
        @Test
        public void d_결과확인() {
            Account acc = new Account(1_000);
            acc.withdraw(5_000);
            assertTrue("잔액은 음수가 될 수 없음", acc.balance >= 0);
        }
    }

    public static void main(String[] args) {
        Result r = JUnitCore.runClasses(AccountTest.class);
        Set<String> failed = new TreeSet<>();
        for (Failure f : r.getFailures()) failed.add(f.getDescription().getMethodName());
        System.out.println(r.getRunCount() + " " + r.getFailureCount() + " " + failed);
    }
}
