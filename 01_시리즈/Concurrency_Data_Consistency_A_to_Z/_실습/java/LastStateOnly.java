import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 같은 실행을 두 가지 검사로 판정해요. 무엇을 세느냐에 따라 결론이 달라져요. */
public class LastStateOnly {
    static boolean take(AtomicBoolean free, CyclicBarrier gate) throws Exception {
        boolean observed = free.get();
        gate.await(5, TimeUnit.SECONDS);
        if (!observed) return false;
        free.set(false);
        return true;
    }

    public static void main(String[] args) throws Exception {
        int rounds = 100, stateOk = 0, winnersOk = 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < rounds; i++) {
                var free = new AtomicBoolean(true);
                var gate = new CyclicBarrier(2);
                var a = pool.submit(() -> take(free, gate));
                var b = pool.submit(() -> take(free, gate));
                int winners = (a.get(8, TimeUnit.SECONDS) ? 1 : 0)
                            + (b.get(8, TimeUnit.SECONDS) ? 1 : 0);
                // #region checks
                if (!free.get()) stateOk++;      // 마지막 상태가 '사용 불가'인가?
                if (winners == 1) winnersOk++;   // 성공한 사람이 한 명인가?
                // #endregion
            }
        }
        System.out.printf("마지막 상태 검사: 통과 %d / %d%n", stateOk, rounds);
        System.out.printf("성공자 수 검사:   통과 %d / %d%n", winnersOk, rounds);
    }
}
