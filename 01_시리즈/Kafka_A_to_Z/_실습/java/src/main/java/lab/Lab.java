package lab;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.serialization.*;

/** 실험마다 되풀이되는 연결과 준비를 모아 뒀어요. 설정을 숨기지 않도록, 실험에서 바꾸는 값은 그 실험의 코드에 적어요. */
public final class Lab {
    private Lab() {}

    /** 실습 브로커의 주소. 브로커를 켜지 않았으면 비어 있어요(TopologyTestDriver만 쓰는 실험은 그래도 돼요). */
    public static final String BS = Objects.requireNonNullElse(System.getenv("BS"), "");

    /** 내 컴퓨터(127.0.0.1)가 아니면 멈춰요. */
    static String local(String bs) {
        if (!bs.matches("127\\.0\\.0\\.1:\\d+(,127\\.0\\.0\\.1:\\d+)*"))
            throw new IllegalArgumentException("실습 브로커의 주소가 없어요. ./single/start.sh 를 먼저 실행해요: '" + bs + "'");
        return bs;
    }

    public static void say(String format, Object... args) { System.out.printf(Locale.ROOT, format + "%n", args); }

    /** 한글을 두 칸으로 세어서 너비를 맞춰요. */
    public static String wide(Object text, int width) {
        String s = String.valueOf(text);
        int w = s.codePoints().map(c -> c >= 0x1100 && (c <= 0x11FF || c >= 0x3000 && c <= 0xD7A3 || c >= 0xFF00 && c <= 0xFF60) ? 2 : 1).sum();
        return s + " ".repeat(Math.max(0, width - w));
    }

    // ---- 토픽 ----
    /** 되풀이해도 겹치지 않는 새 토픽을 만들어요. settings는 "이름=값"이에요. 뽑은 꼬리가 이미 있으면 다시 뽑아요. */
    public static String topic(String name, int partitions, String... settings) throws Exception {
        while (true) {
            try { return exact("lab06-" + name + "-" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000, 0x10000)), partitions, settings); }
            catch (ExecutionException e) { if (!(e.getCause() instanceof TopicExistsException)) throw e; }
        }
    }

    /** 이름을 그대로 써서 만들어요. 다른 토픽 이름 뒤에 -dlt 같은 꼬리를 붙일 때 써요. */
    public static String exact(String full, int partitions, String... settings) throws Exception {
        var configs = new HashMap<String, String>();
        for (String s : settings) configs.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
        try (var admin = admin()) {
            admin.createTopics(List.of(new NewTopic(full, partitions, (short) 1).configs(configs))).all().get(20, TimeUnit.SECONDS);
            for (int i = 0; i < 100; i++) {              // 리더가 정해질 때까지
                try {
                    var d = admin.describeTopics(List.of(full)).allTopicNames().get(5, TimeUnit.SECONDS).get(full);
                    if (d.partitions().size() == partitions && d.partitions().stream().allMatch(p -> p.leader() != null)) { answered(admin, full, partitions); return full; }
                } catch (ExecutionException notYet) { /* 아직 소식이 퍼지지 않았어요 */ }
                Thread.sleep(50);
            }
        }
        throw new IllegalStateException("토픽이 준비되지 않았어요: " + full);
    }

    /** 파티션의 리더가 저마다 직접 답할 때까지 기다려요. 안내장에 리더가 보여도 아직 준비 중일 수 있어요(ch11.JustCreated). */
    static void answered(Admin admin, String topic, int partitions) throws Exception {
        var ask = new HashMap<TopicPartition, OffsetSpec>();
        for (int i = 0; i < partitions; i++) ask.put(new TopicPartition(topic, i), OffsetSpec.latest());
        admin.listOffsets(ask).all().get(20, TimeUnit.SECONDS);
    }

    /** 리더와 복제본의 자리를 정해서 만들어요. 앞에 적은 브로커가 리더예요. 브로커 세 대에서 써요. */
    public static String placed(String name, List<Integer> brokers, String... settings) throws Exception {
        String full = "lab06-" + name + "-" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000, 0x10000));
        var configs = new HashMap<String, String>();
        for (String s : settings) configs.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
        try (var admin = admin()) { admin.createTopics(List.of(new NewTopic(full, Map.of(0, brokers)).configs(configs))).all().get(20, TimeUnit.SECONDS); }
        await(20, "복제본 " + brokers, () -> isr(full).size() == brokers.size());
        try (var admin = admin()) { answered(admin, full, 1); }
        return full;
    }

    /** 지금 따라오고 있는 복제본의 번호. 맨 앞은 리더(없으면 -1)예요. */
    public static List<Integer> isr(String topic) throws Exception {
        try (var admin = admin()) {
            var p = admin.describeTopics(List.of(topic)).allTopicNames().get(10, TimeUnit.SECONDS).get(topic).partitions().get(0);
            int leader = p.leader() == null ? -1 : p.leader().id();
            var out = new ArrayList<>(List.of(leader));
            p.isr().stream().map(n -> n.id()).filter(id -> id != leader).sorted().forEach(out::add);
            return out;
        } catch (ExecutionException retriable) { return List.of(-1); }
    }

    /** 브로커 한 대를 죽이거나(kill) 얼리거나(pause) 되살려요. replicas/cluster.py를 불러요. */
    public static void cluster(String... command) throws Exception {
        var all = new ArrayList<>(List.of("python3", "replicas/cluster.py")); all.addAll(List.of(command));
        var p = new ProcessBuilder(all).redirectErrorStream(true).start(); String told = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IllegalStateException("안 됐어요: " + all + "\n" + told);
    }

    public static Admin admin() { return Admin.create(Map.of("bootstrap.servers", local(BS))); }

    public static String group(String name) { return "lab06-" + name + "-" + UUID.randomUUID().toString().substring(0, 8); }

    // ---- 보내기와 읽기 ----
    /** 문자열을 보내는 프로듀서. settings는 "이름", 값을 번갈아 적어요. */
    public static KafkaProducer<String, String> producer(Object... settings) {
        return new KafkaProducer<>(config(settings), new StringSerializer(), new StringSerializer());
    }

    /** 문자열을 읽는 소비자. 자동 커밋은 끄고, 저장한 위치가 없으면 처음부터 읽어요. */
    public static KafkaConsumer<String, String> consumer(String group, Object... settings) {
        var p = config("enable.auto.commit", "false", "auto.offset.reset", "earliest", "allow.auto.create.topics", "false");
        if (group != null) p.put("group.id", group);
        p.putAll(config(settings));
        return new KafkaConsumer<>(p, new StringDeserializer(), new StringDeserializer());
    }

    public static Properties config(Object... settings) {
        var p = new Properties();
        p.put("bootstrap.servers", local(BS));
        for (int i = 0; i < settings.length; i += 2) p.put(settings[i], settings[i + 1] instanceof Number n ? n.toString() : settings[i + 1]);
        return p;
    }

    public static RecordMetadata send(KafkaProducer<String, String> p, String topic, Integer partition, String key, String value) throws Exception {
        return p.send(new ProducerRecord<>(topic, partition, key, value)).get(20, TimeUnit.SECONDS);
    }

    /** n건이 모일 때까지 poll해요. 시간 안에 안 오면 멈춰요. */
    public static List<ConsumerRecord<String, String>> take(KafkaConsumer<String, String> c, int n) {
        var got = new ArrayList<ConsumerRecord<String, String>>();
        long until = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (got.size() < n) {
            if (System.nanoTime() > until) throw new IllegalStateException(n + "건을 기다렸지만 " + got.size() + "건만 왔어요");
            for (var r : c.poll(Duration.ofMillis(200))) got.add(r);
        }
        return got;
    }

    /** 그동안 새로 온 것을 모두 모아요. 아무것도 안 온다는 것을 볼 때 써요. */
    public static List<ConsumerRecord<String, String>> during(KafkaConsumer<String, String> c, long millis) {
        var got = new ArrayList<ConsumerRecord<String, String>>();
        long until = System.nanoTime() + Duration.ofMillis(millis).toNanos();
        while (System.nanoTime() < until) for (var r : c.poll(Duration.ofMillis(100))) got.add(r);
        return got;
    }

    // ---- 다른 연결로 확인하기 ----
    /** 그룹이 저장한 위치. 없으면 null이에요. 소비자가 아니라 Admin으로 물어요. */
    public static Long saved(String group, String topic, int partition) throws Exception {
        try (var admin = admin()) {
            var o = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get(10, TimeUnit.SECONDS).get(new TopicPartition(topic, partition));
            return o == null ? null : o.offset();
        }
    }

    public static long end(String topic, int partition) throws Exception {
        var tp = new TopicPartition(topic, partition);
        try (var admin = admin()) {
            return admin.listOffsets(Map.of(tp, OffsetSpec.latest())).all().get(10, TimeUnit.SECONDS).get(tp).offset();
        }
    }

    /** 파티션에 남아 있는 가장 앞 번호 */
    public static long start(String topic, int partition) throws Exception {
        var tp = new TopicPartition(topic, partition);
        try (var admin = admin()) {
            return admin.listOffsets(Map.of(tp, OffsetSpec.earliest())).all().get(10, TimeUnit.SECONDS).get(tp).offset();
        }
    }

    /** 브로커의 디스크에 있는 바이트 수(색인 파일은 빼고) */
    public static long size(String topic, int partition) throws Exception {
        try (var admin = admin()) {
            var dirs = admin.describeLogDirs(List.of(1)).allDescriptions().get(10, TimeUnit.SECONDS).get(1);
            return dirs.values().stream().map(d -> d.replicaInfos().get(new TopicPartition(topic, partition))).filter(Objects::nonNull).mapToLong(ReplicaInfo::size).sum();
        }
    }

    /** 그룹 없이, 지금 남아 있는 것을 처음부터 끝까지 모두 읽어요. */
    public static List<ConsumerRecord<String, String>> all(String topic, Object... settings) {
        var got = new ArrayList<ConsumerRecord<String, String>>();
        try (var c = consumer(null, settings)) {
            var parts = c.partitionsFor(topic).stream().map(i -> new TopicPartition(topic, i.partition())).toList();
            c.assign(parts);
            c.seekToBeginning(parts);
            var ends = c.endOffsets(parts);
            long until = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (parts.stream().anyMatch(p -> c.position(p) < ends.get(p))) {
                if (System.nanoTime() > until) throw new IllegalStateException("끝까지 읽지 못했어요");
                for (var r : c.poll(Duration.ofMillis(200))) got.add(r);
            }
        }
        return got;
    }

    public interface Condition { boolean ok() throws Exception; }
    /** 조건이 맞을 때까지 되풀이해서 확인해요. 정한 시간을 넘기면 멈춰요. */
    public static void await(int seconds, String what, Condition condition) throws Exception {
        long until = System.nanoTime() + Duration.ofSeconds(seconds).toNanos();
        while (!condition.ok()) {
            if (System.nanoTime() > until) throw new IllegalStateException(seconds + "초를 기다렸지만 안 됐어요: " + what);
            Thread.sleep(100);
        }
    }

    /** 이 책의 다른 클래스를 따로 떨어진 프로세스로 켜요. 진짜로 죽이거나 얼려 볼 때 써요. */
    public static Process spawn(Class<?> main, String... args) throws Exception {
        var all = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Dstdout.encoding=UTF-8", "-Djava.io.tmpdir=" + System.getProperty("java.io.tmpdir"),
                "-cp", System.getProperty("java.class.path"), main.getName()));
        all.addAll(List.of(args));
        return new ProcessBuilder(all).redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }

    /** 다른 프로세스에 신호를 보내요. STOP은 얼리기, CONT는 녹이기, KILL은 곧바로 죽이기예요. */
    public static void signal(Process p, String name) throws Exception { check(new ProcessBuilder("kill", "-" + name, Long.toString(p.pid())).start().waitFor() == 0, "신호 " + name); }

    public static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
}
