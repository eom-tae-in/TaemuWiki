import java.util.concurrent.atomic.*;

/** 상태가 제자리로 돌아오면 옛날에 읽은 값이 다시 맞아 보여요. 세대 번호를 함께 비교하면 구별돼요. */
public class Generation {
    // #region state
    // 불변 객체: 고치지 않고 새로 만들어 통째로 갈아 끼워요
    record Bike(boolean free, int version) {
        Bike next(boolean free) { return new Bike(free, version + 1); }
    }

    static boolean hold(AtomicReference<Bike> bike, Bike seen) {
        return seen.free() && bike.compareAndSet(seen, seen.next(false));
    }
    static boolean giveBack(AtomicReference<Bike> bike, Bike seen) {
        return !seen.free() && bike.compareAndSet(seen, seen.next(true));
    }
    // #endregion

    public static void main(String[] args) {
        // #region flagOnly
        var flag = new AtomicBoolean(true);
        boolean lateSeen = flag.get();              // 지각한 요청이 '사용 가능'을 읽고 멈춤
        flag.compareAndSet(true, false);            // 다른 사람이 빌림
        flag.compareAndSet(false, true);            // 그리고 반납함
        boolean late = lateSeen && flag.compareAndSet(true, false);
        System.out.println("깃발만 비교: 지각한 요청 " + (late ? "성공" : "거절"));
        // #endregion

        // #region withVersion
        var bike = new AtomicReference<>(new Bike(true, 7));
        Bike old = bike.get();                      // 지각한 요청이 '사용 가능 · 7'을 읽고 멈춤
        hold(bike, bike.get());                     // 다른 사람이 빌림  → 사용 불가 · 8
        giveBack(bike, bike.get());                 // 그리고 반납함     → 사용 가능 · 9
        System.out.println("지금 상태: " + bike.get());
        System.out.println("세대까지 비교: 지각한 요청 " + (hold(bike, old) ? "성공" : "거절"));
        System.out.println("새로 읽은 요청: " + (hold(bike, bike.get()) ? "성공" : "거절") + " " + bike.get());
        // #endregion
        if (bike.get().version() != 10) throw new AssertionError();
    }
}
