import java.util.*;
import java.util.stream.*;

/** 1부 연습문제의 답을 직접 확인하는 프로그램이에요. 문제를 먼저 풀고 보세요. */
public class Answers1 {
    // #region three
    /** 요청 n명이 읽기와 결정을 하는 모든 순서에서 성공자 수별로 순서를 세요. */
    static Map<Integer, Integer> count(int n) {
        var result = new TreeMap<Integer, Integer>();
        walk(new int[n], new boolean[n], true, 0, result);
        return result;
    }
    /** step[i]는 i번 요청이 마친 단계 수, saw[i]는 읽은 값이에요. */
    static void walk(int[] step, boolean[] saw, boolean free, int won,
                     Map<Integer, Integer> result) {
        boolean done = true;
        for (int i = 0; i < step.length; i++) {
            if (step[i] == 2) continue;
            done = false;
            boolean old = saw[i], ok = step[i] == 1 && saw[i];
            if (step[i] == 0) saw[i] = free;
            step[i]++;
            walk(step, saw, free && !ok, won + (ok ? 1 : 0), result);
            step[i]--;
            saw[i] = old;
        }
        if (done) result.merge(won, 1, Integer::sum);
    }
    // #endregion

    // #region orphan
    record Bike(String id, boolean held, int version) {}
    record Approval(String id, String bikeId, int heldVersion) {}
    /** 승인이 있는데 자전거가 그 번호까지 가지 못했으면 어긴 거예요. */
    static List<String> orphans(List<Bike> bikes, List<Approval> approvals) {
        var version = bikes.stream()
                .collect(Collectors.toMap(Bike::id, Bike::version));
        return approvals.stream()
                .filter(a -> version.getOrDefault(a.bikeId(), -1) < a.heldVersion())
                .map(a -> a.id() + ": 승인은 " + a.heldVersion() + "번인데 자전거는 "
                        + version.get(a.bikeId()) + "번")
                .toList();
    }
    // #endregion

    static int plain;
    static volatile int visible;
    static volatile double sink;
    static void slowWork(int seed) {
        double x = seed;
        for (int i = 0; i < 300; i++) x = Math.sqrt(x + i);
        sink = x;
    }
    static int lost(Runnable work) throws Exception {
        plain = visible = 0;
        var a = new Thread(work); var b = new Thread(work);
        a.start(); b.start(); a.join(); b.join();
        return 600_000 - plain - visible;
    }
    // #region moved
    static void before() {   // 계산이 읽기와 쓰기 사이
        for (int i = 0; i < 300_000; i++) {
            int seen = plain;
            slowWork(seen);
            plain = seen + 1;
        }
    }
    static void after() {    // 계산이 쓰기 뒤
        for (int i = 0; i < 300_000; i++) {
            int seen = plain;
            plain = seen + 1;
            slowWork(seen);
        }
    }
    static void afterVolatile() {   // 위와 같고, 값만 volatile
        for (int i = 0; i < 300_000; i++) {
            int seen = visible;
            visible = seen + 1;
            slowWork(seen);
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (int n = 2; n <= 3; n++) {
            var r = count(n);
            int all = r.values().stream().mapToInt(i -> i).sum();
            System.out.printf("요청 %d명: 순서 %d가지, 성공자 수별 %s, 두 명 이상 성공 %d가지%n",
                    n, all, r, all - r.getOrDefault(1, 0));
        }
        if (count(3).get(1) != 90 - count(3).get(2) - count(3).get(3)) throw new AssertionError();
        for (int i = 0; i < 3; i++)
            System.out.printf("코어 %d개, 사라진 수: 계산이 사이에 %,d / 계산이 뒤에 %,d / 뒤에 + volatile %,d%n",
                    Runtime.getRuntime().availableProcessors(), lost(Answers1::before),
                    lost(Answers1::after), lost(Answers1::afterVolatile));
        System.out.println(orphans(List.of(new Bike("B17", false, 7)),
                List.of(new Approval("R1", "B17", 9))));
        System.out.println("반납 뒤의 옛 승인: " + orphans(List.of(new Bike("B17", false, 9)),
                List.of(new Approval("R1", "B17", 8))));
    }
}
