package ch45;

import static lab.Lab.*;

import java.io.File;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.*;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 종이에서 계산한 디스크와 브로커 세 대의 폴더를 직접 잰 것을 견줘요. 파티션 6개, 세 벌, 파티션마다 5MB까지 남기는 토픽이에요. */
public class PaperVsDisk {
    static long du(String... flags) throws Exception {               // 세 대의 폴더에서 이 토픽만
        var all = new ArrayList<>(List.of("du", "-c")); all.addAll(List.of(flags)); return Long.parseLong(Trio.tool("/usr/bin/env", all.toArray(String[]::new)).getLast().split("\\s+")[0]);
    }

    public static void main(String[] args) throws Exception {
        String topic = "lab06-disk-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
        long keep = 5_000_000, segment = 2_000_000; int partitions = 6, copies = 3;
        try (var admin = admin()) { admin.createTopics(List.of(new NewTopic(topic, partitions, (short) copies).configs(Map.of("retention.bytes", "" + keep, "segment.bytes", "" + segment)))).all().get(20, TimeUnit.SECONDS); }
        try (var p = producer("linger.ms", 5)) { for (int i = 0; i < 180_000; i++) p.send(new ProducerRecord<>(topic, i % partitions, "A:R" + i, "x".repeat(400))); }       // 파티션마다 12MB쯤
        Thread.sleep(6000);                                          // 오래된 조각을 지울 때까지
        var dirs = new ArrayList<String>(); long log = 0, apparent = 0; var root = new File(System.getenv("RUN"));
        for (int n = 1; n <= 3; n++) for (File d : Objects.requireNonNull(new File(root, "node" + n + "/data").listFiles((x, name) -> name.startsWith(topic + "-")))) {
            dirs.add(d.getPath()); for (File f : Objects.requireNonNull(d.listFiles())) { apparent += f.length(); if (f.getName().endsWith(".log")) log += f.length(); }
        }
        var flags = new ArrayList<>(List.of("-B1")); flags.addAll(dirs); long real = du(flags.toArray(String[]::new));
        say("%s%s", wide("종이: 남기는 한도 × 6 × 3", 42), "%.0fMB".formatted(keep * partitions * copies / 1e6));
        say("%s%s%n", wide("종이: (남기는 한도 + 조각 하나) × 6 × 3", 42), "%.0fMB".formatted((keep + segment) * partitions * copies / 1e6));
        say("%s%s", wide("디스크: 레코드 파일(.log)의 합", 42), "%.0fMB".formatted(log / 1e6));
        say("%s%s", wide("디스크: 실제로 차지한 것(du)", 42), "%.0fMB".formatted(real / 1e6));
        say("%s%s", wide("디스크: 파일 크기로 보이는 것(ls)", 42), "%.0fMB".formatted(apparent / 1e6));
        try (var admin = admin()) {
            var inner = admin.listTopics(new org.apache.kafka.clients.admin.ListTopicsOptions().listInternal(true)).names().get(20, TimeUnit.SECONDS).stream().filter(t -> t.startsWith("__")).sorted().toList();
            say("%n이 밖에 브로커가 스스로 쓰는 토픽 → %s", inner);
        }
    }
}
