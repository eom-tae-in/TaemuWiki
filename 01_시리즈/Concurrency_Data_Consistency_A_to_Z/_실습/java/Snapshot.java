import java.util.*;
import java.util.concurrent.*;

/** 자전거를 두 대여소 사이에서 옮겨요. 합계는 늘 100대여야 해요. 세는 동안 옮기면 몇 대로 보일까요? */
public class Snapshot {
    // #region parts
    static final ConcurrentHashMap<String, Integer> live =
            new ConcurrentHashMap<>(Map.of("가람역", 50, "누리공원", 50));
    static void moveLive(int n) {
        live.merge("가람역", -n, Integer::sum);
        live.merge("누리공원", n, Integer::sum);       // 이 사이에 세면 합이 달라요
    }
    static int countLive() { return live.values().stream().mapToInt(i -> i).sum(); }
    // #endregion
    // #region whole
    static volatile Map<String, Integer> photo = Map.of("가람역", 50, "누리공원", 50);
    static synchronized void movePhoto(int n) {        // 바꾸는 쪽끼리는 한 번에 하나
        var next = new HashMap<>(photo);
        next.merge("가람역", -n, Integer::sum);
        next.merge("누리공원", n, Integer::sum);
        photo = Map.copyOf(next);                      // 다 만든 뒤 통째로 갈아 끼워요
    }
    static int countPhoto() {
        return photo.values().stream().mapToInt(i -> i).sum();
    }
    // #endregion

    static volatile boolean stop;
    static TreeSet<Integer> watch(Runnable move, Callable<Integer> count) throws Exception {
        stop = false;
        var mover = new Thread(() -> { while (!stop) move.run(); });
        mover.start();
        var seen = new TreeSet<Integer>();
        long end = System.nanoTime() + 500_000_000L;
        while (System.nanoTime() < end) seen.add(count.call());
        stop = true; mover.join();
        return seen;
    }
    static int turn;
    public static void main(String[] args) throws Exception {
        System.out.println("칸마다 바꾸는 지도를 세면: " + watch(() -> moveLive(turn++ % 2 == 0 ? 1 : -1), Snapshot::countLive) + "대로 보임");
        turn = 0;
        var whole = watch(() -> movePhoto(turn++ % 2 == 0 ? 1 : -1), Snapshot::countPhoto);
        System.out.println("통째로 갈아 끼우는 지도를 세면: " + whole + "대로 보임");
        if (!whole.equals(new TreeSet<>(Set.of(100)))) throw new AssertionError();
    }
}
