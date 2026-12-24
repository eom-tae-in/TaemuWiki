package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;

/** 두 대 가운데 하나를 죽여요. 대기 사본이 있으면 남은 하나가 이어받을 때 무엇이 달라지나요? */
public class Standby {
    static final int N = 1_200_000, RIDERS = 300_000;

    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 2); Counter.fill(topic, N, RIDERS);
        say("반납 %,d건, 손님 %,d명, 파티션 2개, 앱 두 대", N, RIDERS);
        for (int standby : new int[] {0, 1}) {
            String app = group("standby"); String[] set = {"num.standby.replicas=" + standby, "session.timeout.ms=6000", "probing.rebalance.interval.ms=60000"};
            try (var one = new Counter.Node(topic, app, Counter.dir(app + "-1"), set); var two = new Counter.Node(topic, app, Counter.dir(app + "-2"), set)) {
                await(90, "나눠 맡기", () -> one.tasks()[0] == 1 && two.tasks()[0] == 1 && one.tasks()[1] == standby && two.tasks()[1] == standby);
                await(90, "모두 세기", () -> caught(app, topic)); Thread.sleep(2000);          // 대기 사본이 따라올 틈
                String key = null; for (int i = 0; i < 50 && key == null; i++) if (one.ask("U" + i).equals("4")) key = "U" + i;
                String his = key; long[] rows = {0}; two.lines.clear(); long died = System.nanoTime(); one.kill();
                double noticed = 0;
                for (String seen = ""; ; ) {
                    String answer = two.ask(his);
                    if (!answer.equals("null") && !seen.equals(answer) && noticed == 0) noticed = (System.nanoTime() - died) / 1e9;    // "모른다"가 아니라 "되살리는 중"이라고 답하기 시작한 때
                    if (answer.equals("4")) break; seen = answer; Thread.sleep(20);
                }
                double back = (System.nanoTime() - died) / 1e9; for (String l : two.lines) if (l.startsWith("RUNNING") || l.startsWith("REBALANCING")) rows[0] = Long.parseLong(l.split(" ")[1]);
                two.lines.clear();
                say("[대기 사본 %d개] 죽음을 알아채기까지 %.1f초, 그 뒤 답할 때까지 %.1f초", standby, noticed, back - noticed);
            }
        }
    }
}
