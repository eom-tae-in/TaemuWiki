package ch20;

import static lab.Lab.*;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import lab.Ledger;
import org.apache.kafka.common.TopicPartition;

/** B01, B02: 반납 한 건을 처리하다 정한 줄에서 프로세스를 진짜로 끝내고, 다시 켠 뒤 원장을 봐요. */
public class StopAt {
    static final String[] LINES = {"아무것도 하기 전", "두 일 사이", "둘 다 끝낸 뒤"};

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args[0], Integer.parseInt(args[1]), args[2], args[3], Path.of(args[4])); return; }
        var pool = Executors.newFixedThreadPool(3); var jobs = new ArrayList<Future<String>>();
        for (String order : List.of("save-first", "work-first", "work-first-guard"))
            for (int stop = 0; stop < 3; stop++) { int s = stop; jobs.add(pool.submit(() -> once(order, s))); }
        for (int i = 0; i < jobs.size(); i++) {
            if (i % 3 == 0) say("%s", new String[] {"위치를 먼저 저장하고 지급", "지급하고 위치를 저장", "지급하고 위치를 저장, 원장에 고유 키"}[i / 3]);
            say("  %s", jobs.get(i).get());
        }
        pool.shutdown();
    }

    static String once(String order, int stop) throws Exception {
        String topic = topic("stop-at", 1), group = group("stop-at");
        try (var ledger = new Ledger(order.endsWith("guard")); var p = producer()) {
            send(p, topic, 0, "A:R1", "E1,200");
            for (int run : new int[] {stop, -1})                                    // 한 번은 정한 줄에서 죽고, 한 번은 끝까지
                spawn(StopAt.class, order, "" + run, topic, group, ledger.file.toString()).waitFor();
            long saved = saved(group, topic, 0);
            return "%s 멈춤 → 지급 %d번, 잔액 %,d점, 밀린 양 %d".formatted(LINES[stop], ledger.rows().size(), ledger.balance(), end(topic, 0) - saved);
        }
    }

    static void child(String order, int stop, String topic, String group, Path file) throws Exception {
        try (var c = consumer(group); var ledger = new Ledger(file)) {
            c.assign(List.of(new TopicPartition(topic, 0)));
            var got = during(c, 1500);
            if (got.isEmpty()) return;                                              // 저장한 위치 뒤에 남은 것이 없어요
            var r = got.get(0);
            die(stop, 0);
            // #region orders
            if (order.equals("save-first")) c.commitSync(); else ledger.pay(r.key(), "보상");
            die(stop, 1);                                                           // 두 일 사이
            if (order.equals("save-first")) ledger.pay(r.key(), "보상"); else c.commitSync();
            // #endregion
            die(stop, 2);
        }
    }
    static void die(int stop, int here) { if (stop == here) Runtime.getRuntime().halt(137); }
}
