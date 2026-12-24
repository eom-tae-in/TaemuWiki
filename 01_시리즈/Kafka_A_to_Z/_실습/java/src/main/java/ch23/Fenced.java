package ch23;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import lab.Crew;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.*;
import org.apache.kafka.common.errors.*;

/** D05: 같은 트랜잭션 ID로 새 프로듀서가 켜지면 옛 프로듀서는 더 나아갈 수 없어요. 옛 주인의 위치 저장도 거절돼요. */
public class Fenced {
    public static void main(String[] args) throws Exception { sameId(); oldOwner(); }

    static void sameId() throws Exception {
        String topic = topic("fenced", 1);
        var old = producer("transactional.id", topic);
        old.initTransactions(); old.beginTransaction(); old.send(new ProducerRecord<>(topic, "A:R1", "옛것")).get();
        say("옛 프로듀서: 트랜잭션을 열고 한 건을 보냄");
        try (var fresh = producer("transactional.id", topic)) {
            fresh.initTransactions();                                       // 여기서 옛 트랜잭션이 취소돼요
            say("새 프로듀서: 같은 트랜잭션 ID로 initTransactions");
            for (String step : List.of("send", "commitTransaction", "abortTransaction")) say("  옛 프로듀서의 %s → %s", step, tryIt(() -> {
                switch (step) { case "send" -> old.send(new ProducerRecord<>(topic, "A:R1", "또")).get(); case "commitTransaction" -> old.commitTransaction(); default -> old.abortTransaction(); }
            }));
            old.close();
            fresh.beginTransaction(); fresh.send(new ProducerRecord<>(topic, "A:R1", "새것")); fresh.commitTransaction();
        }
        say("  확정된 것만 읽기 %s", all(topic, "isolation.level", "read_committed").stream().map(ConsumerRecord::value).toList());
    }

    /** 트랜잭션 ID가 서로 달라도, 그룹에서 쫓겨난 소비자의 위치는 트랜잭션에 넣을 수 없어요. */
    static void oldOwner() throws Exception {
        String topic = topic("old-owner", 1), out = topic("old-owner-out", 1), group = group("old-owner");
        try (var p = producer()) { send(p, topic, 0, "A:R1", "E1"); }
        try (var a = consumer(group, "max.poll.interval.ms", 2000); var pa = producer("transactional.id", out + "-a")) {
            pa.initTransactions(); a.subscribe(List.of(topic));
            var tp = new TopicPartition(topic, 0); var r = take(a, 1).get(0); var meta = a.groupMetadata();
            say("A가 %s을 받고 멈춤, B가 이어받음", r.value());
            try (var crew = new Crew(topic, group, (who, rec) -> {})) {
                crew.join("B"); await(20, "B가 처리", () -> Long.valueOf(1).equals(saved(group, topic, 0)));
                pa.beginTransaction(); pa.send(new ProducerRecord<>(out, "A:R1", "A의 결과")).get();
                say("  A의 sendOffsetsToTransaction → %s", tryIt(() -> { pa.sendOffsetsToTransaction(Map.of(tp, new OffsetAndMetadata(1)), meta); pa.commitTransaction(); }));
                say("  A의 abortTransaction → %s", tryIt(pa::abortTransaction));
            }
        }
        say("  확정된 결과 %s", all(out, "isolation.level", "read_committed").stream().map(ConsumerRecord::value).toList());
    }

    interface Step { void run() throws Exception; }
    static String tryIt(Step s) {
        try { s.run(); return "됨"; }
        catch (ExecutionException e) { return e.getCause().getClass().getSimpleName(); }
        catch (Exception e) { return e.getClass().getSimpleName() + (e.getClass() == KafkaException.class && e.getCause() != null ? "(" + e.getCause().getClass().getSimpleName() + ")" : ""); }
    }
}
