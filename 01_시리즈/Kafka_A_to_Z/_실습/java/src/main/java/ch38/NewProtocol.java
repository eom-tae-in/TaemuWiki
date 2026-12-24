package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.ConfigResource;

/** 일감을 브로커가 나눠 주는 새 방식(group.protocol=streams). 대기 사본의 수도 브로커의 그룹 설정으로 정해요. */
public class NewProtocol {
    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 4);
        for (String protocol : new String[] {"classic", "streams"}) {
            String app = group(protocol);
            // #region standby
            // 새 방식에서는 앱에 적은 num.standby.replicas를 안 봐요
            if (protocol.equals("streams")) try (var admin = admin()) {
                var group = new ConfigResource(ConfigResource.Type.GROUP, app);
                var one = new ConfigEntry("streams.num.standby.replicas", "1");
                admin.incrementalAlterConfigs(Map.of(group, List.of(
                        new AlterConfigOp(one, AlterConfigOp.OpType.SET)))).all().get();
            }
            // #endregion
            Object[] set = {"group.protocol", protocol, "num.standby.replicas", 1};
            try (var a = run(Counter.topology(topic), app, with(set, app + "-a")); var b = run(Counter.topology(topic), app, with(set, app + "-b")); var admin = admin()) {
                await(60, "나눠 맡기", () -> count(a, true) == 2 && count(b, true) == 2 && count(a, false) == 2 && count(b, false) == 2);
                var g = admin.listGroups().all().get().stream().filter(x -> x.groupId().equals(app)).findFirst().get();
                say("%s그룹의 종류 %-10s 앱마다 일감 %d개, 대기 사본 %d개", wide("[" + protocol + "]", 12), g.type().get(), count(a, true), count(a, false));
            }
        }
    }
    static Object[] with(Object[] set, String dir) { var all = new ArrayList<>(List.of(set)); all.addAll(List.of("state.dir", Counter.dir(dir), "session.timeout.ms", 45000)); return all.toArray(); }
    static int count(org.apache.kafka.streams.KafkaStreams s, boolean active) { return s.metadataForLocalThreads().stream().mapToInt(m -> (active ? m.activeTasks() : m.standbyTasks()).size()).sum(); }
}
