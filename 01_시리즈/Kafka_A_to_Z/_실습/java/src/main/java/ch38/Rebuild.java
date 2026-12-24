package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

/** 앱을 끄거나 죽인 뒤 다시 켜요. 몇 줄을 다시 읽어서 되살리나요? */
public class Rebuild {
    static final int N = 400_000, RIDERS = 100_000;

    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 1); Counter.fill(topic, N, RIDERS);
        say("반납 %,d건, 손님 %,d명%n%s%s%s", N, RIDERS, wide("어떻게 다시 켰나", 42), wide("되살린 줄", 14), "켜질 때까지");
        run(topic, "at_least_once"); run(topic, "exactly_once_v2");
    }

    static void run(String topic, String guarantee) throws Exception {
        String app = group("rebuild"), dir = Counter.dir(app), set = "processing.guarantee=" + guarantee; say("[%s]", guarantee);
        try (var first = new Counter.Node(topic, app, dir, set, "session.timeout.ms=6000")) { first.until("RUNNING", 40); await(60, "모두 세기", () -> caught(app, topic) && first.ask("U1").equals("4")); first.quit(); }
        show("정해진 절차로 끄고, 폴더 그대로", topic, app, dir, set, true);
        // 방금 켠 것을 갑자기 죽였어요
        show("kill -9로 죽이고, 폴더 그대로", topic, app, dir, set, true);
        Counter.wipeDir(dir);
        show("폴더가 없는 새 서버에서", topic, app, dir, set, false);
    }

    static void show(String what, String topic, String app, String dir, String set, boolean kill) throws Exception {
        Counter.empty(app);                                     // 앞의 앱이 그룹에서 빠진 뒤에 켜요
        try (var n = new Counter.Node(topic, app, dir, set, "session.timeout.ms=6000")) {
            var r = n.until("RUNNING", 60); String count = n.ask("U1");
            say("%s%s%s", wide(what, 42), wide(String.format("%,d", Long.parseLong(r[1])), 14), String.format("%.1f초   U1의 횟수 %s", Integer.parseInt(r[2]) / 1000.0, count));
            if (kill) { Thread.sleep(1000); n.kill(); } else n.quit();
        }
    }
}
