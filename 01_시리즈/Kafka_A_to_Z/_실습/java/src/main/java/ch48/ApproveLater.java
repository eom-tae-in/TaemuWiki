package ch48;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 손님 스무 명이 B17 하나를 동시에 빌려요. 승인을 그 자리에서 할 때와 이벤트로 미룰 때. */
public class ApproveLater {
    static final int GUESTS = 20;

    // #region approve
    /** 빌릴 수 있을 때만 바뀌어요. 1줄이 바뀌면 내 것이에요. */
    static boolean approve(Pg pg, String guest) throws Exception {
        return pg.run("""
            UPDATE bike SET state = 'IN_USE', user_id = ?, version = version + 1
            WHERE bike_id = 'B17' AND state = 'AVAILABLE'""", guest) == 1;
    }
    // #endregion

    static Pg one() throws Exception { var pg = new Pg("approve"); pg.run("CREATE TABLE bike (bike_id text PRIMARY KEY, state text, user_id text, version int)"); pg.run("INSERT INTO bike VALUES ('B17', 'AVAILABLE', NULL, 7)"); return pg; }

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s", wide("승인하는 방법", 28), wide("첫 답", 26), wide("될지 알기까지", 16), "헛걸음한 손님");
        try (var pg = one(); var crowd = Executors.newFixedThreadPool(GUESTS)) {
            var gate = new CyclicBarrier(GUESTS); var jobs = new ArrayList<Future<double[]>>();
            for (int g = 0; g < GUESTS; g++) { String guest = "U" + g; jobs.add(crowd.submit(() -> { approve(pg, guest); return null; })); }       // 준비 운동
            for (var j : jobs) j.get(); jobs.clear(); pg.run("UPDATE bike SET state = 'AVAILABLE', user_id = NULL");
            for (int g = 0; g < GUESTS; g++) { String guest = "U" + g; jobs.add(crowd.submit(() -> { gate.await(); long t = System.nanoTime(); boolean mine = approve(pg, guest); return new double[] {(System.nanoTime() - t) / 1e6, mine ? 1 : 0}; })); }
            var took = new ArrayList<Double>(); int won = 0; for (var j : jobs) { took.add(j.get()[0]); won += (int) j.get()[1]; } Collections.sort(took);
            say("%s%s%s%s", wide("그 자리에서 DB에 물음", 28), wide("승인 %d명, 거절 %d명".formatted(won, GUESTS - won), 26), wide("%.0fms".formatted(took.get(GUESTS / 2)), 16), "0명");
        }
        String topic = topic("rent-requests", 1);
        try (var pg = one(); var p = producer("linger.ms", 0)) {
            var asked = new ConcurrentHashMap<String, Long>(); var told = new ArrayList<Double>(); var known = new ArrayList<Double>(); int won = 0;
            for (int g = 0; g < GUESTS; g++) { long t = System.nanoTime(); asked.put("U" + g, t); p.send(new ProducerRecord<>(topic, "A:B17", "U" + g)).get(); told.add((System.nanoTime() - t) / 1e6); }
            Thread.sleep(3000);                                                         // 승인하는 소비자가 배포 중이라 3초 늦게 켜졌어요
            try (var c = consumer(group("approve"))) {
                c.subscribe(List.of(topic));
                while (known.size() < GUESTS) for (var r : c.poll(Duration.ofMillis(100))) { if (approve(pg, r.value())) won++; known.add((System.nanoTime() - asked.get(r.value())) / 1e6); }
            }
            Collections.sort(known); say("%s%s%s%s", wide("이벤트로 접수, 나중에 승인", 28), wide("\"접수됐어요\" %d명".formatted(told.size()), 26), wide("%,.0fms".formatted(known.get(GUESTS / 2)), 16), (GUESTS - won) + "명");
        }
    }
}
