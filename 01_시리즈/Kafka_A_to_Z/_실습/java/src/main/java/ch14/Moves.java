package ch14;

import static lab.Lab.*;

import java.util.*;
import lab.Crew;

/** 두 명이 파티션 여섯을 나눠 맡은 그룹에 한 명이 더 와요. 멈춘 파티션이 몇 개인지 프로토콜마다 세요. */
public class Moves {
    public static void main(String[] args) throws Exception {
        run("classic, range(기본)", "group.protocol", "classic");
        run("classic, cooperative", "group.protocol", "classic", "partition.assignment.strategy", "org.apache.kafka.clients.consumer.CooperativeStickyAssignor");
        run("consumer", "group.protocol", "consumer");
    }

    static void run(String name, Object... settings) throws Exception {
        String topic = topic("moves", 6);
        try (var crew = new Crew(topic, group("moves"), (who, r) -> {}, settings)) {
            crew.join("A"); crew.join("B"); crew.settle(2, 6);
            for (var m : crew.members) { m.diary.clear(); m.taken = 0; }
            long t0 = System.nanoTime();
            crew.join("C"); crew.settle(3, 6);
            int put = crew.members.stream().mapToInt(m -> m.taken).sum();
            say("%s → 원래 있던 둘이 내려놓은 파티션 %d개, 자리 잡는 데 %.1f초", name, put, (System.nanoTime() - t0) / 1e9);
            for (var m : crew.members) say("  %s: %s", m.name, m.diary.isEmpty() ? "그대로" : String.join(" → ", m.diary));
        }
    }
}
