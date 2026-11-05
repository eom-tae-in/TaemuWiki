/**
 * 04-01 실습 — 절차지향 방식: 데이터와 함수가 따로
 *   java Procedural.java
 */
public class Procedural {
    // 데이터: 계좌 = 잔액 하나 (C의 struct처럼)
    static class AccountData { long balance; }

    // 함수: 데이터를 받아서 처리
    static void deposit(AccountData a, long amount)  { a.balance += amount; }
    static boolean withdraw(AccountData a, long amount) {
        if (a.balance < amount) return false;          // 규칙: 잔액보다 많이 못 뺌
        a.balance -= amount;
        return true;
    }

    public static void main(String[] args) {
        AccountData acc = new AccountData();
        deposit(acc, 10_000);
        withdraw(acc, 3_000);
        System.out.println("정상 흐름: " + acc.balance);

        // 그런데 누구든 데이터를 직접 바꿀 수 있어요 — 규칙을 우회!
        acc.balance -= 50_000;                         // withdraw를 안 거침
        deposit(acc, -1_000);                          // 음수 입금도 막지 않음
        System.out.println("규칙이 깨진 잔액: " + acc.balance);
    }
}
