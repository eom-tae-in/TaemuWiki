package ch40;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;

/** 컨트롤러를 하나씩 꺼 가며, 이미 있는 토픽의 쓰기와 읽기, 새 토픽 만들기, 리더 교체가 각각 되는지 봐요. ROLES=split으로 켠 클러스터가 필요해요. */
public class NoMajority {
    static String topic; static int made = 0, sent = 0;

    public static void main(String[] args) throws Exception {
        topic = placed("majority", List.of(1, 2, 3), "min.insync.replicas=2"); String other = placed("majority-b", List.of(1, 2, 3), "min.insync.replicas=2");
        try (var p = producer()) { send(p, topic, 0, "A:R0", "E0"); }
        say("%s%s%s%s", wide("상황", 34), wide("쓰기", 8), wide("읽기", 8), "새 토픽");
        look("컨트롤러 셋 모두 켜짐");
        int active = quorum().leaderId();
        cluster("kill", "" + active);
        look("활성 컨트롤러가 죽음 (둘 남음)");
        var left = new ArrayList<>(List.of(101, 102, 103)); left.remove((Integer) active);
        cluster("kill", "" + left.get(0));
        look("하나만 남음");

        say("%n[컨트롤러가 하나일 때 팔로워인 3번이 멈칫하면]");
        String mine = topic; topic = other; int kept = sent;
        try (var p = producer()) { send(p, topic, 0, "A:R0", "E0"); }
        cluster("pause", "3"); Thread.sleep(12_000);
        say("12초 뒤 쓰기: %s", write()); cluster("resume", "3"); Thread.sleep(1500); say("3번이 돌아온 뒤 쓰기: %s", write());
        topic = mine; sent = kept;

        say("%n[컨트롤러가 하나일 때 리더인 1번 브로커도 죽으면]");
        cluster("kill", "1");
        long t = System.nanoTime(); Thread.sleep(20_000);
        say("%.0f초 뒤 쓰기: %s", (System.nanoTime() - t) / 1e9, write());
        say("컨트롤러를 하나 되살려요");
        t = System.nanoTime();
        cluster("boot", "" + left.get(0));
        await(60, "새 리더", () -> isr(topic).get(0) > 1);
        say("%.0f초 안에 새 리더 %d번, ISR %s, 쓰기: %s", Math.ceil((System.nanoTime() - t) / 1e9), isr(topic).get(0), isr(topic), write());
        say("남은 값: %s", all(topic).stream().map(r -> r.value()).toList());
    }

    static void look(String when) throws Exception { say("%s%s%s%s", wide(when, 34), wide(write(), 8), wide(read(), 8), create()); }

    // #region ask
    static String write() {
        try (var p = producer("request.timeout.ms", 2000, "delivery.timeout.ms", 6000, "max.block.ms", 6000)) {
            send(p, topic, 0, "A:R1", "E" + (sent + 1)); sent++; return "됨";
        } catch (Exception e) { return "안 됨"; }
    }
    static String read() { return all(topic).size() == sent + 1 ? "됨" : "안 됨"; }
    static String create() {
        try (var admin = admin()) {
            var one = new NewTopic(topic + "-" + ++made, 1, (short) 1);
            admin.createTopics(List.of(one), new CreateTopicsOptions().timeoutMs(6000)).all().get();
            return "됨";
        } catch (Exception e) { return "안 됨 (" + e.getCause().getClass().getSimpleName() + ")"; }
    }
    // #endregion
}
