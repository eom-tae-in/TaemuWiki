import java.util.*;
import java.util.function.*;

/** 2부 연습문제의 답을 실행으로 확인해요. java AnswersPart2.java */
public class AnswersPart2 {
    public static void main(String[] args) { parcel(); library(); coupon(); map(); }

    // ---------- 04. 택배 요금 ----------
    static String right(int g) { return g < 1 || g > 20_000 ? "거절" : g <= 5_000 ? "4000" : g <= 10_000 ? "6000" : "9000"; }
    static String wrong(int g) { return g < 1 || g > 20_000 ? "거절" : g < 5_000 ? "4000" : g <= 10_000 ? "6000" : "9000"; }

    static void parcel() {
        System.out.println("[04] 틀린 코드와 처음 달라지는 값");
        for (int[] picks : new int[][]{{3_000, 7_000, 15_000}, {0, 1, 5_000, 5_001, 10_000, 10_001, 20_000, 20_001}}) {
            var found = Arrays.stream(picks).filter(g -> !right(g).equals(wrong(g))).boxed().toList();
            System.out.println("  고른 값 " + picks.length + "개 → 달라진 값 " + found);
        }
        System.out.println("  5,040g: 그대로 " + right(5_040) + ", 5.0kg으로 반올림한 뒤 " + right((int) (Math.round(5_040 / 100.0) * 100)));
    }

    // ---------- 05. 도서관 대출 ----------
    record Loan(boolean member, boolean overdue, boolean full, boolean reserved, boolean mine) {}
    static String decide(Loan q, boolean bug) {
        if (!q.member) return "가입 안내";
        if (q.overdue && !(bug && q.reserved && q.mine)) return "연체";
        if (q.full) return "권수 초과";
        if (q.reserved && !q.mine) return "예약됨";
        return "대출";
    }

    static void library() {
        List<Loan> feasible = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            Loan q = new Loan((i & 1) > 0, (i & 2) > 0, (i & 4) > 0, (i & 8) > 0, (i & 16) > 0);
            if (q.reserved || !q.mine) feasible.add(q);
        }
        System.out.println("[05] 가능한 조합 " + feasible.size() + "개, 결과 " + new TreeSet<>(feasible.stream().map(q -> decide(q, false)).toList()));
        Loan single = new Loan(true, true, false, false, false), dashed = new Loan(true, true, false, true, true);
        System.out.println("  연체만: 기대 " + decide(single, false) + ", 실제 " + decide(single, true));
        System.out.println("  연체 + 내가 예약한 책: 기대 " + decide(dashed, false) + ", 실제 " + decide(dashed, true));
    }

    // ---------- 06. 쿠폰 사용과 복원 ----------
    static class Coupon {
        final boolean remembers; boolean used; final Map<String, String> done = new HashMap<>();
        Coupon(boolean remembers) { this.remembers = remembers; }
        String on(String event) {
            if (event.equals("취소")) { if (!used) return "409"; used = false; return "복원"; }
            if (remembers && done.containsKey(event)) return done.get(event);
            if (used) return done.containsKey(event) ? done.get(event) : "409";
            used = true; done.put(event, "사용 " + event); return "사용 " + event;
        }
    }

    static void coupon() {
        String[] events = {"주문1", "주문2", "취소"};
        for (int length = 1; length <= 4; length++) for (int code = 0; code < Math.pow(3, length); code++) {
            List<String> order = new ArrayList<>();
            for (int i = 0, c = code; i < length; i++, c /= 3) order.add(events[c % 3]);
            Coupon good = new Coupon(true), bad = new Coupon(false);
            for (String e : order) {
                String g = good.on(e), b = bad.on(e);
                if (!g.equals(b) || good.used != bad.used) {
                    System.out.println("[06] 가장 짧은 반례 " + order + ": 답 " + g + " / " + b + ", 쿠폰 사용됨 " + good.used + " / " + bad.used);
                    return;
                }
            }
        }
    }

    // ---------- 07. 길 찾기 ----------
    static final int N = 6, FAR = 1_000_000;
    static int[][] roads(Random r) {
        int[][] d = new int[N][N];
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) d[i][j] = i == j ? 0 : r.nextInt(3) == 0 ? 1 + r.nextInt(9) : FAR;
        return d;
    }
    static int[][] shortest(int[][] road) {
        int[][] d = new int[N][]; for (int i = 0; i < N; i++) d[i] = road[i].clone();
        for (int k = 0; k < N; k++) for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
        return d;
    }
    static int[][] bothWays(int[][] road) {
        int[][] r = new int[N][N];
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) r[i][j] = Math.min(road[i][j], road[j][i]);
        return shortest(r);
    }
    static void map() {
        Map<String, UnaryOperator<int[][]>> apps = new LinkedHashMap<>();
        apps.put("맞는 구현", AnswersPart2::shortest);
        apps.put("언제나 0", road -> new int[N][N]);
        apps.put("일방통행 무시", AnswersPart2::bothWays);
        apps.put("바로 이어진 길만", road -> road);
        System.out.println("[07] 지도 2,000장에서 관계가 깨졌나");
        apps.forEach((name, app) -> {
            boolean self = false, detour = false, blocked = false;
            Random r = new Random(7);
            for (int t = 0; t < 2_000; t++) {
                int[][] road = roads(r), d = app.apply(road);
                for (int a = 0; a < N; a++) { self |= d[a][a] != 0; for (int b = 0; b < N; b++) for (int c = 0; c < N; c++) detour |= d[a][c] < FAR + 100 && d[a][c] > d[a][b] + d[b][c]; }
                int x = r.nextInt(N), y = (x + 1 + r.nextInt(N - 1)) % N; road[x][y] = FAR;
                int[][] after = app.apply(road);
                for (int a = 0; a < N; a++) for (int b = 0; b < N; b++) blocked |= after[a][b] < d[a][b];
            }
            int[][] one = roads(new Random(1)); for (int[] row : one) Arrays.fill(row, FAR); for (int i = 0; i < N; i++) one[i][i] = 0;
            one[0][1] = 3; one[1][2] = 4;                      // 0 → 1 → 2, 모두 일방통행
            int[][] d = app.apply(one);
            System.out.printf("  %-10s 제자리는 0: %s | 돌아가면 더 짧지 않음: %s | 길을 막으면 줄지 않음: %s | 예 0→2는 7, 2→0은 없음: %s%n",
                    name, ok(self), ok(detour), ok(blocked), ok(d[0][2] != 7 || d[2][0] < FAR));
        });
    }
    static String ok(boolean broken) { return broken ? "깨짐" : "지킴"; }
}
