package lab;

import java.io.*;
import java.net.*;
import java.util.*;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;

/** Kafka에 처음 이어질 때 일어나는 일을 봐요.
 *  kk Meet map 주소            받은 주소록: 파티션마다 어느 서버의 어느 주소인지
 *  kk Meet conns 주소          언제 어디로 연결이 열리는지
 *  kk Meet send 주소 [설정=값]  글 하나를 보내고 얼마 만에 되거나 실패하는지. topic=pair처럼 토픽도 바꿀 수 있어요
 *  kk Meet bytes 주소          요청 하나와 답을 바이트로 */
class Meet {
    static long start = System.nanoTime();
    static void say(String f, Object... a) { System.out.printf("%5.1f초  %s%n", (System.nanoTime() - start) / 1e9, String.format(f, a)); }
    static Properties conf(String at, String... more) { var p = new Properties(); p.put("bootstrap.servers", at); p.put("key.serializer", StringSerializer.class); p.put("value.serializer", StringSerializer.class);
        for (String m : more) p.put(m.split("=")[0], m.split("=", 2)[1]); return p; }

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "map" -> { try (var p = new KafkaProducer<String, String>(conf(a[1]))) {
                for (var i : p.partitionsFor("bikes").stream().sorted(Comparator.comparing(x -> x.partition())).toList()) System.out.printf("bikes-%d  리더 %d번 = %s:%d%n", i.partition(), i.leader().id(), i.leader().host(), i.leader().port()); } }
            case "conns" -> { try (var p = new KafkaProducer<String, String>(conf(a[1]))) { Thread.sleep(500); show("만든 직후");
                p.partitionsFor("bikes"); Thread.sleep(300); show("주소록을 받은 뒤");
                for (int i = 0; i < 3; i++) { p.send(new ProducerRecord<>("bikes", i, null, "빌려줌")).get(); show("bikes-" + i + "에 보낸 뒤"); } }
                Thread.sleep(500); var c = conf(a[1], "group.id=g1", "auto.offset.reset=earliest", "key.deserializer=" + StringDeserializer.class.getName(), "value.deserializer=" + StringDeserializer.class.getName());
                try (var in = new KafkaConsumer<String, String>(c)) { in.subscribe(List.of("bikes")); int n = 0; while (n < 3) n += in.poll(java.time.Duration.ofMillis(200)).count(); show("읽는 앱(Consumer) 하나"); } }
            case "send" -> { var topic = Arrays.stream(a).filter(x -> x.startsWith("topic=")).findFirst().orElse("topic=bikes").substring(6); var more = Arrays.stream(a).skip(2).filter(x -> !x.startsWith("topic=")).toArray(String[]::new); System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "warn");
                try (var p = new KafkaProducer<String, String>(conf(a[1], more))) { start = System.nanoTime();
                    try { var m = p.send(new ProducerRecord<>(topic, 0, null, "빌려줌")).get(); say("됐어요: %s-%d의 %d번째", topic, m.partition(), m.offset()); }
                    catch (Exception e) { var c = e.getCause() == null ? e : e.getCause(); say("실패: %s: %s", c.getClass().getSimpleName(), c.getMessage()); }
                    p.close(java.time.Duration.ZERO); }
                catch (org.apache.kafka.common.KafkaException e) { say("시작도 못 함: %s: %s", e.getCause().getClass().getSimpleName(), e.getCause().getMessage()); } }
            case "bytes" -> { var at = a[1].split(":"); try (var s = new Socket(at[0], Integer.parseInt(at[1]))) {
                var body = new ByteArrayOutputStream(); var o = new DataOutputStream(body); o.writeShort(18); o.writeShort(0); o.writeInt(7); o.writeShort(3); o.write("app".getBytes());
                var out = new DataOutputStream(s.getOutputStream()); out.writeInt(body.size()); out.write(body.toByteArray()); out.flush();
                System.out.println("보냄  " + HexFormat.ofDelimiter(" ").formatHex(body.toByteArray()) + "  (앞에 길이 " + body.size() + ")");
                var in = new DataInputStream(s.getInputStream()); int len = in.readInt(); byte[] r = in.readNBytes(len);
                System.out.println("받음  " + HexFormat.ofDelimiter(" ").formatHex(r, 0, 16) + " …  (앞에 길이 " + len + ")"); } }
        }
    }
    static void show(String when) throws Exception {
        var out = new String(new ProcessBuilder("ss", "-tnH", "state", "established", "dst", "10.0.20.48/28").start().getInputStream().readAllBytes());
        var to = new TreeMap<String, Integer>(); for (var l : out.lines().toList()) to.merge(l.trim().split("\\s+")[3].split(":")[0], 1, Integer::sum);
        System.out.println(when + "  연결 " + to.values().stream().mapToInt(i -> i).sum() + "개 " + to);
    }
}
