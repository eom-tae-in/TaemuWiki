package ch15;

import static lab.Lab.*;

import lab.Crew;

/** 파티션 셋에 소비자 넷. 한 명은 쉬다가, 일하던 한 명이 나가면 이어받아요. */
public class Idle {
    public static void main(String[] args) throws Exception {
        String topic = topic("idle", 3);
        try (var crew = new Crew(topic, group("idle"), (who, r) -> {}, "group.protocol", "consumer")) {
            for (int i = 1; i <= 4; i++) crew.join("소비자" + i);
            crew.settle(4, 3);
            say("넷일 때: %s", crew.board());
            var worker = crew.members.stream().filter(m -> !m.holds.isEmpty()).findFirst().orElseThrow();
            worker.leave(); crew.settle(3, 3);
            say("%s이 나간 뒤: %s", worker.name, crew.board());
        }
    }
}
