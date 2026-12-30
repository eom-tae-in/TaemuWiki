import java.util.*;

/** 요청 수를 묶는 다섯 방법. 시계 대신 숫자를 넘겨서 늘 같은 결과가 나와요.  java Limits.java */
class Limits {
    interface Limit { boolean ok(double now); }               // now는 초

    /** 고정 창: 10초마다 0으로 되돌리는 숫자 하나 */
    static Limit fixed(int max, double window) {
        return new Limit() { long box = -1; int n;
            public boolean ok(double now) {
                long b = (long) (now / window); if (b != box) { box = b; n = 0; }
                return n < max && ++n > 0; } };
    }
    /** 이동 창 기록: 지난 10초의 시각을 모두 적어 둬요 */
    static Limit log(int max, double window) {
        var q = new ArrayDeque<Double>();
        return now -> { while (!q.isEmpty() && q.peek() <= now - window) q.poll();
            return q.size() < max && q.add(now); };
    }
    /** 이동 창 어림: 앞 창의 수를 겹친 만큼만 더해요 */
    static Limit sliding(int max, double window) {
        return new Limit() { long box = -1; int n, before;
            public boolean ok(double now) {
                long b = (long) (now / window); if (b != box) { before = b == box + 1 ? n : 0; box = b; n = 0; }
                double left = 1 - (now - b * window) / window;
                return before * left + n < max && ++n > 0; } };
    }
    /** 토큰 버킷: 초당 rate개씩 차고 burst개까지 모여요 */
    static Limit token(double rate, double burst) {
        return new Limit() { double have = burst, last;
            public boolean ok(double now) {
                have = Math.min(burst, have + (now - last) * rate); last = now;
                if (have < 1) return false; have--; return true; } };
    }
    /** 새는 버킷: 받은 것을 초당 rate개씩만 내보내요. 줄이 size를 넘으면 거절 */
    static class Leaky { final double rate; final int size; double free; Leaky(double rate, int size) { this.rate = rate; this.size = size; }
        double leave(double now) {                            // 나가는 시각. 거절이면 -1
            double at = Math.max(now, free); if ((at - now) * rate > size) return -1; free = at + 1 / rate; return at; } }

    static int most(List<Double> t, double span) {            // 어느 span초를 잡아도 가장 많이 지나간 수
        int best = 0, j = 0; for (int i = 0; i < t.size(); i++) { while (t.get(i) - t.get(j) >= span - 1e-9) j++; best = Math.max(best, i - j + 1); } return best;
    }
    static void run(String name, List<Double> in, Limit l) { var out = new ArrayList<Double>(); for (double t : in) if (l.ok(t)) out.add(t); show(name, out); }
    static void show(String name, List<Double> out) {
        System.out.printf("%-12s 통과 %3d   10초에 가장 많이 %3d   1초에 가장 많이 %3d%n", name, out.size(), most(out, 10), most(out, 1)); }

    static void all(List<Double> in) {
        run("고정 창", in, fixed(100, 10)); run("이동 창 기록", in, log(100, 10)); run("이동 창 어림", in, sliding(100, 10));
        run("토큰 버킷", in, token(10, 20));
        var k = new Leaky(10, 20); var out = new ArrayList<Double>(); for (double t : in) { double o = k.leave(t); if (o >= 0) out.add(o); } show("새는 버킷", out);
    }
    public static void main(String[] a) {
        var edge = new ArrayList<Double>();                   // 9.5초부터 1초 동안 200번
        for (int i = 0; i < 200; i++) edge.add(9.5 + i / 200.0);
        System.out.println("창의 경계에 몰림(9.5~10.5초에 200번)"); all(edge);
        var steady = new ArrayList<Double>();                 // 초당 8번씩 30초, 사이에 20번이 한꺼번에
        for (int i = 0; i < 240; i++) { steady.add(i / 8.0); if (i == 120) for (int j = 0; j < 20; j++) steady.add(i / 8.0); }
        System.out.println("고르게 오다 한 번 몰림(초당 8번, 15초에 20번 더)"); all(steady);
    }
}
