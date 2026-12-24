package ch44;

import static lab.Lab.*;

import java.util.*;
import lab.*;
import org.apache.kafka.clients.admin.QuorumInfo;

/** 브로커와 컨트롤러가 하나씩 빠질 때 첫 화면의 숫자가 어떻게 바뀌는지 봐요. 컨트롤러는 101, 102, 103번이에요(ROLES=split). */
public class HealthBoard {
    static double sum(List<Integer> nodes, String name) throws Exception {
        double all = 0;
        for (int n : nodes) try (var jmx = Jmx.node(n)) { all += jmx.orZero(name, "Value"); }
        return all;
    }

    // #region behind
    /** 5초 넘게 따라오지 못한 컨트롤러의 수. 꺼진 것도 여기에 걸려요. */
    static long behind(QuorumInfo q) {
        long now = System.currentTimeMillis();
        return q.voters().stream()
                .filter(v -> now - v.lastCaughtUpTimestamp().orElse(0) > 5000).count();
    }
    // #endregion

    static void look(String when, String topic, List<Integer> brokers, List<Integer> controllers) throws Exception {
        String wrote; try (var p = producer("delivery.timeout.ms", 5000, "request.timeout.ms", 2000)) { send(p, topic, null, "A:R1", "E1"); wrote = "성공"; } catch (Exception e) { wrote = Trio.why(e); }
        say("%s%s%s%s%s%s%d", wide(when, 22), wide(wrote, 12),
                wide("%.0f".formatted(sum(controllers, "kafka.controller:type=KafkaController,name=ActiveControllerCount")), 16),
                wide("%.0f".formatted(sum(controllers, "kafka.controller:type=KafkaController,name=FencedBrokerCount") / controllers.size()), 14),
                wide("%.0f".formatted(sum(brokers, "kafka.server:type=ReplicaManager,name=UnderReplicatedPartitions")), 14),
                wide("%.0f".formatted(sum(brokers, "kafka.server:type=ReplicaManager,name=AtMinIsrPartitionCount")), 14), behind(Trio.quorum()));
    }

    public static void main(String[] args) throws Exception {
        String topic = placed("board", List.of(1, 2, 3), "min.insync.replicas=2"); Thread.sleep(2000);
        say("%s%s%s%s%s%s%s", wide("", 22), wide("쓰기", 12), wide("활성 컨트롤러", 16), wide("빠진 브로커", 14), wide("덜 복제됨", 14), wide("최소에 걸림", 14), "뒤처진 컨트롤러");
        look("모두 켜짐", topic, List.of(1, 2, 3), List.of(101, 102, 103));
        int idle = List.of(101, 102, 103).stream().filter(i -> { try { return i != Trio.quorum().leaderId(); } catch (Exception e) { throw new IllegalStateException(e); } }).findFirst().get();
        cluster("kill", "" + idle); Thread.sleep(8000);
        look("컨트롤러 하나 꺼짐", topic, List.of(1, 2, 3), List.of(101, 102, 103).stream().filter(i -> i != idle).toList());
        cluster("boot", "" + idle); await(30, "컨트롤러", () -> behind(Trio.quorum()) == 0);
        cluster("kill", "3"); await(40, "ISR 2", () -> isr(topic).size() == 2); Thread.sleep(1000);
        look("브로커 하나 꺼짐", topic, List.of(1, 2), List.of(101, 102, 103));
        cluster("boot", "3"); await(40, "ISR 3", () -> isr(topic).size() == 3); Thread.sleep(1000);
        look("모두 돌아옴", topic, List.of(1, 2, 3), List.of(101, 102, 103));
    }
}
