import java.util.*;

/** 1초에 200번 부르는 값을 60초 두고, 새로 만드는 데 1초 걸려요. 만료마다 몇 번 만드는지 2000바퀴를 세요. */
class EarlyRefresh {
    public static void main(String[] args) {
        for (boolean early : new boolean[] { false, true }) {
            Random dice = new Random(1);
            double now = 0, ttl = 60, took = 1, expiry = ttl; long made = 0, rounds = 0;
            PriorityQueue<Double> building = new PriorityQueue<>();                      // 만들고 있는 것이 끝나는 시각
            while (rounds < 2000) {
                now += -Math.log(dice.nextDouble()) / 200;                               // 다음 손님이 오는 시각
                while (!building.isEmpty() && building.peek() <= now) { expiry = building.poll() + ttl; if (building.isEmpty()) rounds++; }
                double lead = early ? took * -Math.log(dice.nextDouble()) : 0;           // 손님마다 다르게, 만료를 조금 당겨서 봐요
                if (now + lead >= expiry) { made++; building.add(now + took); }
            }
            System.out.printf("%s 만료마다 %.1f번%n", early ? "일찍 만들기" : "만료 뒤에  ", (double) made / rounds);
        }
    }
}
