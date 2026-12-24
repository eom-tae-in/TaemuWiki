package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.kafka.clients.admin.*;

/** 3.8.1로 켠 세 대를 손님을 받는 채로 4.2.2로 바꿔요. 실행 파일 바꾸기와 기능 수준 확정하기가 따로인 것을 봐요. */
public class Upgrade {
    static final String OLD = System.getenv("OLD_HOME"), NEW = System.getenv("NEW_HOME"), RUN = System.getenv("RUN");
    static String topic;

    public static void main(String[] args) throws Exception {
        topic = placed("upgrade", List.of(1, 2, 3), "min.insync.replicas=2");
        var stop = new AtomicBoolean(); var ok = new ArrayList<String>(); int[] bad = {0};
        var sender = new Thread(() -> { try (var p = producer("linger.ms", 0)) { for (int i = 0; !stop.get(); i++) { try { send(p, topic, 0, "A:R1", "E" + i); ok.add("E" + i); } catch (Exception e) { bad[0]++; } Thread.sleep(10); } } catch (InterruptedException e) { } });
        sender.setDaemon(true); sender.start(); features("시작"); newProtocol();
        // #region roll
        var order = System.getenv("CTRL").equals(ctrlOnBrokers()) ? List.of(1, 2, 3) : List.of(101, 102, 103, 1, 2, 3);   // 따로 켰으면 컨트롤러 먼저
        for (int node : order) {
            cluster("stop", "" + node);
            cluster("use", "" + node, NEW);                     // 4.2.2의 실행 파일로 바꿔요
            cluster("boot", "" + node);
            await(90, "ISR 3", () -> isr(topic).size() == 3);
        }
        // #endregion
        say("%n바꾼 차례: %s", order); features("모두 4.2.2로 켬"); newProtocol();
        swap(3, OLD); say("  3번만 3.8.1로 되돌리기: %s", up(3)); swap(3, NEW); say("  3번을 다시 4.2.2로: %s", up(3));
        await(90, "ISR 3", () -> isr(topic).size() == 3);

        for (int i = 0; i < 4; i++) {
            say("%n$ kafka-features.sh upgrade --release-version 4.2");
            var told = tool(NEW + "/bin/kafka-features.sh", "--bootstrap-server", BS, "upgrade", "--release-version", "4.2").stream().filter(x -> !x.isBlank()).toList();
            var no = java.util.regex.Pattern.compile("Broker (\\d+) does not support.*").matcher(told.get(0));
            if (!no.find()) { told.forEach(x -> say("  %s", x)); break; }
            say("  %s%n  %s", no.group(), told.getLast()); cluster("stop", no.group(1)); cluster("boot", no.group(1)); await(90, "ISR 3", () -> isr(topic).size() == 3);
            say("  → %s번을 한 번 더 껐다 켜요", no.group(1));
        }
        Thread.sleep(1500); features("확정한 뒤"); newProtocol();

        say("%n$ kafka-features.sh downgrade --release-version 3.8");
        tool(NEW + "/bin/kafka-features.sh", "--bootstrap-server", BS, "downgrade", "--release-version", "3.8").stream().filter(x -> !x.isBlank())
            .map(x -> x.replaceAll(".*had an error: ", "").replace(". Can't", ".%n  Can't".formatted())).distinct().forEach(x -> say("  %s", x));
        swap(3, OLD); say("  3번을 3.8.1로 되돌리기: %s", up(3)); swap(3, NEW); say("  3번을 다시 4.2.2로: %s", up(3));
        await(90, "ISR 3", () -> isr(topic).size() == 3); stop.set(true); sender.join();
        var there = new HashSet<>(all(topic).stream().map(r -> r.value()).toList());
        say("%n그동안 보낸 것: 성공 %s, 실패 %d건, 성공했는데 토픽에 없는 것 %d건", ok.size() > 1000 ? "1,000건 넘게" : ok.size() + "건", bad[0], ok.stream().filter(v -> !there.contains(v)).count());
    }

    /** 브로커가 컨트롤러를 겸하면 투표자의 번호가 브로커의 번호와 같아요 */
    static String ctrlOnBrokers() throws Exception { return quorum().voters().stream().allMatch(v -> v.replicaId() < 100) ? System.getenv("CTRL") : ""; }
    static void swap(int node, String home) throws Exception { cluster("stop", "" + node); cluster("use", "" + node, home); }
    static String up(int node) throws Exception {
        try { cluster("boot", "" + node); return "켜짐"; }
        catch (IllegalStateException e) {
            var lines = Files.readAllLines(Path.of(RUN, "node" + node, "server.log")); Collections.reverse(lines);
            return "못 켜짐%n    ".formatted() + lines.stream().filter(x -> x.matches(".*(IllegalArgument|No MetadataVersion|not supported|Unsupported|incompatible).*")).findFirst().orElse(lines.get(0));
        }
    }
    static void features(String when) throws Exception {
        try (var admin = admin()) {
            // #region features
            var f = admin.describeFeatures().featureMetadata().get();
            var done = f.finalizedFeatures();            // 클러스터가 지금 쓰기로 한 수준
            var can = f.supportedFeatures();             // 물어본 브로커가 할 수 있는 범위
            // #endregion
            say("%n[%s]", when);
            for (String n : List.of("metadata.version", "group.version", "eligible.leader.replicas.version", "kraft.version"))
                say("  %-34s 지금 %s, 할 수 있는 최대 %s", n, done.containsKey(n) ? name(n, done.get(n).maxVersionLevel()) : "0", can.containsKey(n) ? name(n, can.get(n).maxVersion()) : "모름");
        }
    }
    static String name(String feature, short level) { return feature.equals("metadata.version") ? "수준 " + level : "" + level; }

    /** 4.0부터 정식인 새 소비자 프로토콜을 써 봐요. */
    static void newProtocol() throws Exception {
        String told; try (var c = consumer(group("up"), "group.protocol", "consumer")) { c.subscribe(List.of(topic)); take(c, 1); told = "됨"; } catch (Exception e) { told = why(e); }
        say("  새 소비자 프로토콜(group.protocol=consumer): %s", told);
    }
}
