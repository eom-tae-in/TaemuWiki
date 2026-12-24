package ch41;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.ExecutionException;

/** 사본이 한 벌뿐인 토픽과 세 벌인 토픽. 2번 브로커가 죽으면 각각 어떻게 될까요? */
public class OneCopy {
    public static void main(String[] args) throws Exception {
        String one = placed("one-copy", List.of(2)), three = placed("three-copies", List.of(2, 1, 3), "min.insync.replicas=2");
        for (String t : List.of(one, three)) try (var p = producer()) { send(p, t, 0, "A:R1", "E1"); }
        cluster("kill", "2");
        await(30, "빠짐", () -> !isr(three).contains(2) && isr(one).get(0) < 1);
        look("2번이 죽은 뒤", one, three);
        cluster("boot", "2"); await(60, "돌아옴", () -> isr(one).get(0) == 2 && isr(three).size() == 3);
        look("2번이 돌아온 뒤", one, three);
    }
    static void look(String when, String... topics) throws Exception {
        say("%n[%s]", when);
        for (String t : topics) {
            var p = part(t); String told, read;
            try (var q = producer("max.block.ms", 3000, "request.timeout.ms", 1000, "delivery.timeout.ms", 3000)) { told = "성공, 오프셋 " + send(q, t, 0, "A:R1", "E2").offset(); }
            catch (ExecutionException e) { told = e.getCause().getClass().getSimpleName(); } catch (Exception e) { told = e.getClass().getSimpleName(); }
            try { read = all(t, "default.api.timeout.ms", 5000).stream().map(r -> r.value()).toList().toString(); } catch (Exception e) { read = "못 읽음"; }
            say("사본 %d벌  리더 %s  쓰기: %s, 읽기: %s", p.replicas().size(), p.leader() == null ? "없음" : p.leader().id() + "번", told, read);
        }
    }
}
