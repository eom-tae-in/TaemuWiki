import java.util.*;

/** 줄을 셈으로 흉내 내요. 손님 백만 명이 무작위로 와서 빈 자리에 앉고, 자리가 없으면 먼저 온 차례대로 기다려요.
    java Line.java 자리수 모양 사용률…          모양은 fixed(늘 같은 시간), exp(들쭉날쭉), mix(백에 하나가 50배)
    java Line.java split 줄수 모양 사용률…      자리마다 줄을 따로 서고, 손님은 아무 줄이나 골라요
    한 번 일하는 시간은 평균 1이에요. 그래서 나오는 값은 "일하는 시간의 몇 배"예요 */
class Line {
    static final int PEOPLE = 1_000_000;

    static double work(Random r, String shape) {
        return switch (shape) { case "exp" -> -Math.log(1 - r.nextDouble()); case "mix" -> (r.nextDouble() < 0.01 ? 50 : 1) / 1.49; default -> 1; };
    }

    static double[] run(int seats, String shape, double use) {
        var r = new Random(4); var free = new PriorityQueue<Double>(); for (int k = 0; k < seats; k++) free.add(0.0);
        double now = 0; var stay = new double[PEOPLE]; double waited = 0;
        for (int k = 0; k < PEOPLE; k++) {
            now += -Math.log(1 - r.nextDouble()) / (use * seats);          // 다음 손님이 와요
            double start = Math.max(now, free.poll()), w = work(r, shape); // 가장 먼저 비는 자리에 앉아요
            free.add(start + w); waited += start - now; stay[k] = start - now + w;
        }
        Arrays.sort(stay);
        return new double[] {waited / PEOPLE, stay[PEOPLE / 2], stay[(int) (PEOPLE * 0.99)]};
    }

    public static void main(String[] a) {
        boolean split = a[0].equals("split"); int from = split ? 1 : 0, seats = Integer.parseInt(a[from]); String shape = a[from + 1];
        for (int k = from + 2; k < a.length; k++) {
            double use = Double.parseDouble(a[k]); double[] v = run(split ? 1 : seats, shape, use);   // 줄을 따로 서면 자리 하나짜리 가게가 여러 개예요
            System.out.printf("%s 자리 %d개, 사용률 %.0f%%: 기다린 시간 평균 %.2f배, 머문 시간 P50 %.1f배, P99 %.1f배%n", split ? "줄을 따로," : "한 줄,", seats, use * 100, v[0], v[1], v[2]);
        }
    }
}
