package ch12;

import static lab.Lab.*;

import java.util.concurrent.Semaphore;
import lab.Crew;

/** 한 건에 10ms가 걸리는 일을 300건. 사람을 늘려도 파티션 수에서 멈추고, 모두가 한 문 앞에 서면 늘려도 그대로예요. */
public class MoreHands {
    public static void main(String[] args) throws Exception {
        for (int people : new int[] {1, 3, 6}) say("파티션 3개, 소비자 %d명 → %.1f초", people, run(3, people, 99));
        say("파티션 6개, 소비자 6명 → %.1f초", run(6, 6, 99));
        say("파티션 6개, 소비자 6명, 모두 같은 줄을 잠금 → %.1f초", run(6, 6, 1));
    }

    static double run(int partitions, int people, int doors) throws Exception {
        String topic = topic("hands", partitions);
        var door = new Semaphore(doors);
        // #region work
        Crew.Work work = (who, record) -> {
            door.acquire();                       // DB의 같은 줄을 잠그면 한 명씩만 들어가요
            try { Thread.sleep(10); } finally { door.release(); }
        };
        // #endregion
        try (var crew = new Crew(topic, group("hands"), work, "max.poll.records", 10)) {
            for (int i = 1; i <= people; i++) crew.join("소비자" + i);
            crew.settle(people, partitions);
            try (var producer = producer()) {
                for (int i = 0; i < 300; i++) producer.send(new org.apache.kafka.clients.producer.ProducerRecord<>(topic, i % partitions, "k", "E" + i));
                producer.flush();
                long t0 = System.nanoTime();
                await(60, "300건", () -> WhoGets.sum(crew) >= 300);
                return (System.nanoTime() - t0) / 1e9;
            }
        }
    }
}
