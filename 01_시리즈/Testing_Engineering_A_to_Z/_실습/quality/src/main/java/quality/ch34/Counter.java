package quality.ch34;

/** 같은 요금을 하나씩 세어 구해요. 바꿔 본 코드가 어떻게 분류되는지 보려고 일부러 네 모양을 담았어요. */
public class Counter {
    // #region counter
    public static long price(long seconds) {
        long won = 0;
        for (long start = 1; start <= seconds; start += 600) won += 200;
        return won;
    }
    public static long larger(long a, long b) {
        return a > b ? a : b;                   // 같을 때는 어느 쪽을 줘도 같아요
    }
    public static long members(long won) {      // 아무 테스트도 부르지 않아요
        return won / 2;
    }
    // #endregion
}
