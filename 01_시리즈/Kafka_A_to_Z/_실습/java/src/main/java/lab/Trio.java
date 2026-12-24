package lab;

import java.io.File;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.*;
import org.apache.kafka.common.record.FileRecords;

/** 브로커 세 대를 안팎에서 들여다봐요. 브로커에 묻는 것과, 디스크의 파일을 직접 여는 것을 나눠 놨어요. */
public final class Trio {
    private Trio() {}

    /** 디스크에 적힌 한 줄. epoch는 그것을 받은 리더의 대(代)예요. */
    public record Row(long offset, int epoch, String key, String value) {
        @Override public String toString() { return offset + ":" + value; }
    }

    static final String RUN = System.getenv("RUN");

    /** 그 브로커의 디스크에 있는 것을 처음부터 끝까지 읽어요. 브로커가 꺼졌거나 얼었어도 읽을 수 있어요. */
    public static List<Row> disk(int node, String topic) throws Exception {
        var out = new ArrayList<Row>();
        var files = new File(RUN + "/node" + node + "/data/" + topic + "-0").listFiles((d, name) -> name.endsWith(".log"));
        if (files == null) return out;
        Arrays.sort(files);
        for (File f : files) try (var records = FileRecords.open(f, false)) {
            for (var batch : records.batches()) for (var r : batch)
                out.add(new Row(r.offset(), batch.partitionLeaderEpoch(), text(r.key()), text(r.value())));
        }
        return out;
    }

    /** 디스크에 있는 것의 다음 번호. 로그 끝 위치(LEO)예요. */
    public static long diskEnd(int node, String topic) throws Exception {
        var rows = disk(node, topic); return rows.isEmpty() ? 0 : rows.getLast().offset() + 1;
    }

    static String text(java.nio.ByteBuffer b) {
        if (b == null) return null;
        var bytes = new byte[b.remaining()]; b.duplicate().get(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** 한 노드의 접속 주소 */
    public static String at(int broker) { return Lab.BS.split(",")[broker - 1]; }

    /** 컨트롤러들이 지금 누구를 리더로 뽑았고, 누가 어디까지 따라왔는지 */
    public static QuorumInfo quorum() throws Exception {
        try (var admin = Lab.admin()) { return admin.describeMetadataQuorum().quorumInfo().get(20, TimeUnit.SECONDS); }
    }

    /** 0번 파티션의 리더, 복제본, ISR, ELR */
    public static TopicPartitionInfo part(String topic) throws Exception {
        try (var admin = Lab.admin()) {
            return admin.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic).partitions().get(0);
        }
    }

    public static List<Integer> ids(List<Node> nodes) { return nodes == null ? List.of() : nodes.stream().map(n -> n.id()).sorted().toList(); }

    /** Kafka 배포본의 명령줄 도구를 돌려서 나온 줄들 */
    public static List<String> tool(String name, String... args) throws Exception {
        var all = new ArrayList<>(List.of(name.contains("/") ? name : System.getenv("KAFKA_HOME") + "/bin/" + name)); all.addAll(List.of(args));
        var p = new ProcessBuilder(all).redirectErrorStream(true).start();
        var lines = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList();
        p.waitFor(); return lines;
    }

    /** 그 노드가 활성 컨트롤러면 한 번 껐다 켜서 자리를 넘기게 해요. 브로커가 빠진 것과 컨트롤러가 바뀐 것이 섞이지 않게요. */
    public static void onlyBroker(int node, String topic) throws Exception {
        for (int i = 0; i < 5 && quorum().leaderId() == node; i++) {
            Lab.cluster("stop", "" + node); Lab.cluster("boot", "" + node);
            Lab.await(60, "ISR 3", () -> Lab.isr(topic).size() == 3);
        }
        if (Lab.isr(topic).get(0) != part(topic).replicas().get(0).id()) try (var admin = Lab.admin()) {      // 원래 리더로 되돌려요
            admin.electLeaders(ElectionType.PREFERRED, Set.of(new TopicPartition(topic, 0))).all().get(20, TimeUnit.SECONDS);
        }
    }

    /** 예외의 속 이름만 */
    public static String why(Throwable e) { while (e.getCause() != null && e instanceof java.util.concurrent.ExecutionException) e = e.getCause(); return e.getClass().getSimpleName(); }

    /** 얼린 브로커가 있어도 묻는 일이 막히지 않게, 켜져 있는 두 대에게만 짧게 묻는 창구예요. */
    public static final class Watch implements AutoCloseable {
        final Admin admin; final String topic;
        public Watch(String topic, int... alive) {
            this.topic = topic;
            admin = Admin.create(Map.of("bootstrap.servers", String.join(",", Arrays.stream(alive).mapToObj(Trio::at).toList()), "request.timeout.ms", "700", "default.api.timeout.ms", "15000", "retry.backoff.ms", "20"));
        }
        /** 지금의 ISR. 맨 앞이 리더예요. */
        public List<Integer> isr() throws Exception {
            var p = again(() -> admin.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS)).get(topic).partitions().get(0);
            int leader = p.leader() == null ? -1 : p.leader().id();
            var out = new ArrayList<>(List.of(leader)); ids(p.isr()).stream().filter(i -> i != leader).forEach(out::add); return out;
        }
        /** 하이 워터마크. 소비자가 읽을 수 있는 끝이에요. */
        public long high() throws Exception {
            var tp = new TopicPartition(topic, 0);
            return again(() -> admin.listOffsets(Map.of(tp, OffsetSpec.latest())).all().get(20, TimeUnit.SECONDS)).get(tp).offset();
        }
        /** 얼린 브로커에게 물었다가 시간이 다 되면 다시 물어요. */
        static <T> T again(java.util.concurrent.Callable<T> ask) throws Exception {
            for (int i = 0; ; i++) try { return ask.call(); } catch (java.util.concurrent.ExecutionException e) { if (i == 20) throw e; }
        }
        @Override public void close() { admin.close(java.time.Duration.ZERO); }
    }
}
