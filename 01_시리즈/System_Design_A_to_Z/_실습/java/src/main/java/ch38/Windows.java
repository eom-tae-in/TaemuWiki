package ch38;

import static lab.Lab.*;

import java.util.*;

/** 한 사람이 1분에 100번까지예요. 0:59에 100번, 1:00에 또 100번 눌러요. 세는 방법마다 몇 번을 들여보낼까요? 시간은 숫자예요. */
public class Windows {
    interface Limit { boolean pass(double t); }

    // #region fixed
    static Limit fixed() {                             // 분마다 새 칸에 세요
        var count = new HashMap<Long, Integer>();
        return t -> count.merge((long) (t / 60), 1, Integer::sum) <= 100;
    }
    // #endregion
    // #region log
    static Limit log() {                               // 지난 60초의 시각을 모두 적어요
        var times = new ArrayDeque<Double>();
        return t -> {
            while (!times.isEmpty() && times.peek() <= t - 60) times.poll();
            return times.size() < 100 && times.add(t);
        };
    }
    // #endregion
    // #region sliding
    static Limit sliding() {                           // 앞 칸을 지난 만큼 덜어 세요
        var count = new HashMap<Long, Integer>();
        return t -> {
            long w = (long) (t / 60); double part = t / 60 - w;
            double seen = count.getOrDefault(w - 1, 0) * (1 - part) + count.getOrDefault(w, 0);
            if (seen >= 100) return false;
            count.merge(w, 1, Integer::sum); return true;
        };
    }
    // #endregion
    // #region bucket
    static Limit bucket(int size) {                    // 1초에 100/60개씩 차는 표 통
        double[] s = {size, 0};                        // 남은 표, 마지막으로 본 시각
        return t -> {
            s[0] = Math.min(size, s[0] + (t - s[1]) * 100 / 60); s[1] = t;
            if (s[0] < 1) return false;
            s[0]--; return true;
        };
    }
    // #endregion
    static int burst(Limit l, double from) { int n = 0; for (int i = 0; i < 100; i++) if (l.pass(from + i * 0.005)) n++; return n; }   // 0.5초에 100번
    static int steady(Limit l) { int n = 0; for (int i = 0; i < 540; i++) if (l.pass(i)) n++; return n; }                             // 1초에 한 번씩 9분
    public static void main(String[] a) {
        say("세는 방법       0:59의 100번  1:00의 100번  2초 동안  1초에 한 번씩 540번  적어 둘 것");
        record Way(String name, java.util.function.Supplier<Limit> make, String memory) {}
        for (var w : List.of(new Way("고정 창", Windows::fixed, "숫자 1개"), new Way("시각 모두 적기", Windows::log, "시각 100개"), new Way("미끄러지는 창", Windows::sliding, "숫자 2개"), new Way("표 통, 크기 100", () -> bucket(100), "숫자 2개"), new Way("표 통, 크기 20", () -> bucket(20), "숫자 2개"))) {
            var l = w.make.get(); int first = burst(l, 59), second = burst(l, 60); say("%s%3d번 %13d번 %10d번 %14d번         %s", pad(w.name, 20), first, second, first + second, steady(w.make.get()), w.memory);
        }
    }
}
