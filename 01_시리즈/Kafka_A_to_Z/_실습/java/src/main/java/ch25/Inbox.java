package ch25;

import static lab.Lab.*;

import java.util.*;
import lab.*;
import org.apache.kafka.common.TopicPartition;

/** B03~B05: 기준 세 줄을 PostgreSQL 원장으로 처리해요. 지급하고 위치를 저장하기 전에 한 번 멈추고, 충돌도 한 번 더 읽어요. */
public class Inbox {
    public static void main(String[] args) throws Exception {
        String topic = topic("inbox", 1), group = group("inbox");
        try (var pg = new Pg("inbox", "rewards"); var p = producer()) {
            for (String v : List.of("E1,200", "E2,200", "E1,900")) send(p, topic, 0, "A:R1", v);
            for (int save : new int[] {-1, 1, 99}) {                       // 어디까지 위치를 저장하고 멈추나: 안 함, 1번까지, 끝까지
                try (var c = consumer(group)) {
                    c.assign(List.of(new TopicPartition(topic, 0)));
                    for (var r : during(c, 1000)) {
                        say("%d번 %s → %s", r.offset(), r.value(), Rewards.apply(pg, Rewards.Event.of(r)));
                        if (save == -1) break;                            // 지급만 하고 멈춰요
                        if (r.offset() <= save) c.commitSync(Map.of(new TopicPartition(topic, 0), new org.apache.kafka.clients.consumer.OffsetAndMetadata(r.offset() + 1)));
                    }
                }
                say("  멈춤. 저장한 위치 %s", saved(group, topic, 0));
            }
            say("수신 기록 %s", pg.rows("SELECT event_id, content FROM inbox ORDER BY 1"));
            say("지급 원장 %s", pg.rows("SELECT tenant_id, ride_id, points, event_id FROM payout"));
            say("충돌 %s", pg.rows("SELECT source_offset || '번', event_id, reason, state FROM conflict"));
            say("잔액 %,d점", 1000 + pg.number("SELECT points FROM balance"));
        }
    }
}
