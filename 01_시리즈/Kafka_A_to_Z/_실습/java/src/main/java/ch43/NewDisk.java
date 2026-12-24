package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;

/** 3번의 디스크를 새것으로 갈아요. 사본이 세 벌인 토픽과 한 벌인 토픽이 각각 어떻게 돌아오는지 봐요(ROLES=split). */
public class NewDisk {
    public static void main(String[] args) throws Exception {
        String three = placed("three", List.of(1, 2, 3), "min.insync.replicas=2"), one = placed("one", List.of(3));
        try (var p = producer("max.request.size", 2_000_000, "buffer.memory", 64_000_000)) {
            for (int i = 0; i < 50; i++) send(p, three, 0, "A:R1", "x".repeat(1_000_000)); for (int i = 0; i < 5; i++) send(p, one, 0, "A:R1", "E" + i);
        }
        await(20, "복제", () -> diskEnd(3, three) == 50);
        look("갈기 전", three, one);
        cluster("stop", "3"); cluster("wipe", "3"); long t = System.nanoTime(); cluster("boot", "3");
        await(120, "ISR 3", () -> isr(three).size() == 3);
        say("%n새 디스크로 켜고 %.0f초 만에 세 벌짜리의 ISR이 3이 됨", Math.ceil((System.nanoTime() - t) / 1e9)); Thread.sleep(1000);
        look("간 뒤", three, one);
    }
    static void look(String when, String... topics) throws Exception {
        say("[%s]", when);
        for (String x : topics) { String n; try { n = all(x).size() + "건"; } catch (Exception e) { n = "못 읽음 (" + why(e) + ")"; }
            say("%s 리더 %s, 3번 디스크에 %d건, 읽으면 %s", wide(x.contains("three") ? "사본 세 벌" : "사본 한 벌", 12), isr(x).get(0) < 0 ? "없음" : isr(x).get(0) + "번", disk(3, x).size(), n); }
    }
}
