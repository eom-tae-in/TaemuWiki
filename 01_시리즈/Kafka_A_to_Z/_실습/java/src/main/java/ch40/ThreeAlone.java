package ch40;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.ExecutionException;
import org.apache.kafka.clients.admin.*;

/** 세 대를 저마다 --standalone으로 준비하면 무엇이 생기는지, 한 대씩 따로 물어봐요. ALONE=1로 켠 세 대가 필요해요. */
public class ThreeAlone {
    static Admin only(int node) { return Admin.create(Map.of("bootstrap.servers", at(node))); }

    public static void main(String[] args) throws Exception {
        try (var a = only(1)) {
            a.createTopics(List.of(new NewTopic("lab06-returns", 1, (short) 1))).all().get();
            try { a.createTopics(List.of(new NewTopic("lab06-three", 1, (short) 3))).all().get(); }
            catch (ExecutionException e) { say("1번에 복제본 3개를 부탁하면%n  %s%n  %s%n", e.getCause().getClass().getSimpleName(), e.getCause().getMessage().replace(": ", ":%n    ".formatted()).replace(" because", "%n    because".formatted())); }
        }
        say("물은 곳  클러스터 ID              아는 브로커  투표자  lab06-returns");
        var ids = new HashSet<String>();
        for (int node : List.of(1, 2, 3)) try (var a = only(node)) {
            // #region ask
            var c = a.describeCluster();
            var voters = a.describeMetadataQuorum().quorumInfo().get().voters();
            boolean has = a.listTopics().names().get().contains("lab06-returns");
            // #endregion
            ids.add(c.clusterId().get());
            say("%d번      %s   %s          %s     %s", node, c.clusterId().get(), c.nodes().get().stream().map(n -> n.id()).toList(), voters.stream().map(v -> v.replicaId()).toList(), has ? "있음" : "없음");
        }
        say("%n클러스터 ID는 %d가지", ids.size());
    }
}
