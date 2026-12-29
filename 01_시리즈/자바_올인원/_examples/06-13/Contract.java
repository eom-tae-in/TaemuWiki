/** 계약에 의한 설계: 사전 조건·사후 조건·불변식을 코드로 적어 보기 */
public class Contract {
    /** 계좌. 불변식: 0 ≤ balance, balance + 나간 돈 == 들어온 돈 */
    static class Account {
        private long balance, in, out;
        private final long feeBug;                               // 0이 아니면 일부러 넣은 버그
        Account(long open, long feeBug) { balance = in = open; this.feeBug = feeBug; assert invariant(); }

        private boolean invariant() { return balance >= 0 && balance + out == in; }

        /** 사전 조건: 0 < amount ≤ balance. 사후 조건: 잔액이 정확히 amount만큼 줄어든다. */
        long withdraw(long amount) {
            if (amount <= 0) throw new IllegalArgumentException("출금액은 양수: " + amount);          // 사전 조건 ①
            if (amount > balance) throw new IllegalStateException("잔액 " + balance + " < 출금 " + amount); // 사전 조건 ②
            long before = balance;

            balance -= amount + feeBug;
            out += amount;

            assert balance == before - amount : "사후 조건 깨짐: " + before + " - " + amount + " ≠ " + balance;
            assert invariant() : "불변식 깨짐";
            return balance;
        }
    }

    static void call(String who, Account a, long amount) {
        try { System.out.println(who + " withdraw(" + amount + ") → 잔액 " + a.withdraw(amount)); }
        catch (RuntimeException e) { System.out.println(who + " withdraw(" + amount + ") → 호출자 잘못: " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        catch (AssertionError e) { System.out.println(who + " withdraw(" + amount + ") → 내 코드 잘못: AssertionError: " + e.getMessage()); }
    }

    public static void main(String[] args) {
        System.out.println("assert 켜짐? " + Contract.class.desiredAssertionStatus());
        Account ok = new Account(1_000, 0);
        call("정상 계좌", ok, 300);
        call("정상 계좌", ok, -5);
        call("정상 계좌", ok, 5_000);
        call("버그 계좌", new Account(1_000, 10), 300);
    }
}
