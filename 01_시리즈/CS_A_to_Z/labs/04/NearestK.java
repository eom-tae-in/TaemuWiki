import java.util.*;

/** 가장 가까운 대여소 K개를 네 가지 방법으로 찾아 답과 일의 양을 비교해요. */
public class NearestK {
    record Station(int id, double x, double y) {}            // 단위는 미터인 평면 좌표
    static double dist2(Station s, double x, double y) { distances++; double dx = s.x - x, dy = s.y - y; return dx * dx + dy * dy; }
    static long distances;                                    // 거리를 계산한 횟수

    static final Comparator<double[]> NEAR = Comparator.<double[]>comparingDouble(a -> a[0]).thenComparingDouble(a -> a[1]);

    static List<Integer> bySort(List<Station> all, double x, double y, int k) {
        double[][] d = new double[all.size()][];
        for (int i = 0; i < d.length; i++) d[i] = new double[]{dist2(all.get(i), x, y), all.get(i).id};
        Arrays.sort(d, NEAR);
        return ids(Arrays.asList(d).subList(0, Math.min(k, d.length)));
    }

    // region heap
    /** 크기 K인 "가장 먼 것이 위로 오는" 힙. 새 후보가 맨 위보다 가까우면 바꿔요. */
    static void offer(PriorityQueue<double[]> worstOnTop, double[] candidate, int k) {
        if (worstOnTop.size() < k) worstOnTop.add(candidate);
        else if (NEAR.compare(candidate, worstOnTop.peek()) < 0) { worstOnTop.poll(); worstOnTop.add(candidate); }
    }

    static List<Integer> byHeap(List<Station> all, double x, double y, int k) {
        PriorityQueue<double[]> top = new PriorityQueue<>(NEAR.reversed());
        for (Station s : all) offer(top, new double[]{dist2(s, x, y), s.id}, k);
        return ids(new ArrayList<>(top));
    }
    // endregion

    // region grid
    /** 지도를 정사각형 칸으로 나눠 두고, 내 칸에서 바깥으로 한 겹씩 넓혀요. */
    static class Grid {
        final double cell;
        final Map<Long, List<Station>> cells = new HashMap<>();
        final int maxRing;

        Grid(List<Station> all, double cell, double width) {
            this.cell = cell;
            this.maxRing = (int) Math.ceil(width / cell) + 1;
            for (Station s : all) cells.computeIfAbsent(key(at(s.x), at(s.y)), z -> new ArrayList<>()).add(s);
        }
        int at(double v) { return (int) Math.floor(v / cell); }
        static long key(int cx, int cy) { return ((long) cx << 32) ^ (cy & 0xffffffffL); }

        List<Integer> nearest(double x, double y, int k) {
            PriorityQueue<double[]> top = new PriorityQueue<>(NEAR.reversed());
            int cx = at(x), cy = at(y);
            for (int ring = 0; ring <= maxRing; ring++) {
                for (int gx = cx - ring; gx <= cx + ring; gx++)
                    for (int gy = cy - ring; gy <= cy + ring; gy++) {
                        // 이번 겹만
                        if (Math.max(Math.abs(gx - cx), Math.abs(gy - cy)) != ring) continue;
                        for (Station s : cells.getOrDefault(key(gx, gy), List.of()))
                            offer(top, new double[]{dist2(s, x, y), s.id}, k);
                    }
                // 다음 겹의 어떤 점도 이 거리보다 가까울 수 없어요
                double border = Math.min(Math.min(x - (cx - ring) * cell, (cx + ring + 1) * cell - x),
                                         Math.min(y - (cy - ring) * cell, (cy + ring + 1) * cell - y));
                if (top.size() == k && top.peek()[0] < border * border) break;
            }
            return ids(new ArrayList<>(top));
        }

        // 틀린 방법
        List<Integer> onlyMyCell(double x, double y, int k) {
            PriorityQueue<double[]> top = new PriorityQueue<>(NEAR.reversed());
            for (Station s : cells.getOrDefault(key(at(x), at(y)), List.of())) offer(top, new double[]{dist2(s, x, y), s.id}, k);
            return ids(new ArrayList<>(top));
        }
    }
    // endregion

    static List<Integer> ids(List<double[]> found) {
        List<double[]> copy = new ArrayList<>(found);
        copy.sort(NEAR);
        return copy.stream().map(a -> (int) a[1]).toList();
    }

    public static void main(String[] args) {
        double width = 30_000;                                // 가로세로 30km
        int n = 50_000, k = 5, queries = 200;
        Random r = new Random(17);
        List<Station> all = new ArrayList<>();
        for (int i = 0; i < n; i++) all.add(new Station(i, r.nextDouble() * width, r.nextDouble() * width));
        Grid grid = new Grid(all, 300, width);
        double[][] at = new double[queries][];
        for (int i = 0; i < queries; i++) at[i] = new double[]{r.nextDouble() * width, r.nextDouble() * width};

        System.out.printf("대여소 %,d곳, 가까운 %d곳을 %d번 물음. 칸 한 변 300m%n%n", n, k, queries);
        List<List<Integer>> answer = new ArrayList<>();
        for (int round = 0; round < 3; round++) {             // 앞의 두 번은 워밍업
            boolean print = round == 2;
            answer = run("전부 정렬", at, k, null, print, (x, y) -> bySort(all, x, y, k));
            run("크기 5인 힙", at, k, answer, print, (x, y) -> byHeap(all, x, y, k));
            run("격자 + 힙", at, k, answer, print, (x, y) -> grid.nearest(x, y, k));
            run("내 칸만 보기", at, k, answer, print, (x, y) -> grid.onlyMyCell(x, y, k));
        }

        System.out.println("\n경계에 선 사람. 칸의 끝 (299, 150)에서 가장 가까운 1곳");
        List<Station> two = List.of(new Station(1, 10, 150), new Station(2, 301, 150));
        Grid g = new Grid(two, 300, 600);
        System.out.println("  내 칸만 보면 " + g.onlyMyCell(299, 150, 1).get(0) + "번(289m), 제대로 찾으면 " + g.nearest(299, 150, 1).get(0) + "번(2m)");
    }

    interface Query { List<Integer> run(double x, double y); }
    static List<List<Integer>> run(String name, double[][] at, int k, List<List<Integer>> answer, boolean print, Query q) {
        distances = 0;
        List<List<Integer>> out = new ArrayList<>();
        long start = System.nanoTime();
        for (double[] p : at) out.add(q.run(p[0], p[1]));
        double us = (System.nanoTime() - start) / 1e3 / at.length;
        int same = 0;
        if (answer == null) same = out.size(); else for (int i = 0; i < out.size(); i++) if (out.get(i).equals(answer.get(i))) same++;
        if (print) System.out.printf("%-12s 한 번에 거리 계산 %,8.0f번, %,8.1fµs, 정답 %d/%d%n", name, (double) distances / at.length, us, same, out.size());
        return out;
    }
}
