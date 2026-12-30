import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;

/** 브로커 하나만 막혔을 때 앱에서 보이는 것.  java -cp <kk의 lib> Third.java
 *  map               주소록: 조각마다 리더의 번호와 주소
 *  send              자전거 30대의 알림을 보내고, 조각마다 몇 개가 되고 안 됐는지
 *  read              브로커마다 자기가 맡은 읽기 그룹을 하나씩 골라, 8초 동안 처음부터 읽어 보고 조각마다 몇 개를 받았는지
 *  reach             세 브로커의 주소에 하나씩 닿아 보기 */
class Third {
    static final String AT = "kafka1:9092,kafka2:9092,kafka3:9092", TOPIC = "alerts";
    static Map<String, Object> conf(Object... more) { var m = new HashMap<String, Object>(Map.of("bootstrap.servers", AT)); for (int i = 0; i < more.length; i += 2) m.put((String) more[i], more[i + 1]); return m; }
    static String why(Throwable e) { while (e.getCause() != null) e = e.getCause(); return e.getClass().getSimpleName() + ": " + e.getMessage(); }

    static int slot(String group) { return (group.hashCode() & 0x7fffffff) % 50; }      // 그룹의 이름이 __consumer_offsets의 어느 조각에 가는지. 그 조각의 리더가 그룹을 맡아요
    static List<Integer> homes(Admin ad) throws Exception {
        for (int i = 0; ; i++) try { return ad.describeTopics(List.of("__consumer_offsets")).allTopicNames().get().get("__consumer_offsets").partitions().stream().map(p -> p.leader().id()).toList(); }
            catch (ExecutionException e) { if (i == 0) ad.listConsumerGroupOffsets("first").partitionsToOffsetAndMetadata(); Thread.sleep(500); }      // 아무도 안 읽었으면 아직 없어요. 한 번 물으면 Kafka가 만들어요
    }

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "map" -> { try (var ad = Admin.create(conf())) { ad.describeTopics(List.of(TOPIC)).allTopicNames().get().get(TOPIC).partitions()
                .forEach(p -> System.out.printf("%s-%d  리더 %d번 = %s:%d%n", TOPIC, p.partition(), p.leader().id(), p.leader().host(), p.leader().port())); homes(ad); } }
            case "send" -> {
                var p = new KafkaProducer<String, String>(conf("delivery.timeout.ms", 10000, "request.timeout.ms", 4000, "socket.connection.setup.timeout.ms", 3000, "key.serializer", StringSerializer.class, "value.serializer", StringSerializer.class));
                var ok = new TreeMap<Integer, Integer>(); var bad = new TreeMap<Integer, Integer>(); var words = new TreeSet<String>(); var all = new ArrayList<Future<RecordMetadata>>(); long t = System.nanoTime();
                p.partitionsFor(TOPIC);
                for (int bike = 1; bike <= 30; bike++) { int part = Math.floorMod(org.apache.kafka.common.utils.Utils.murmur2(("bike-" + bike).getBytes()) & 0x7fffffff, 3);
                    all.add(p.send(new ProducerRecord<>(TOPIC, "bike-" + bike, "반납됨"), (m, e) -> { synchronized (ok) { if (e == null) ok.merge(part, 1, Integer::sum); else { bad.merge(part, 1, Integer::sum); words.add(why(e)); } } })); }
                for (var f : all) try { f.get(); } catch (ExecutionException e) { }
                for (int i = 0; i < 3; i++) System.out.printf("%s-%d  됨 %2d  안 됨 %2d%n", TOPIC, i, ok.getOrDefault(i, 0), bad.getOrDefault(i, 0));
                words.forEach(w -> System.out.println(w)); System.out.printf("%.1f초%n", (System.nanoTime() - t) / 1e9); p.close(Duration.ZERO);
            }
            case "read" -> {
                List<Integer> homes; try (var ad = Admin.create(conf())) { homes = homes(ad); }
                for (int b = 1; b <= 3; b++) { int n = 1; while (homes.get(slot("group-" + n)) != b) n++; var group = "group-" + n;
                    try (var c = new KafkaConsumer<String, String>(conf("group.id", group, "auto.offset.reset", "earliest", "enable.auto.commit", false, "socket.connection.setup.timeout.ms", 3000, "key.deserializer", StringDeserializer.class, "value.deserializer", StringDeserializer.class))) {
                        c.subscribe(List.of(TOPIC)); var got = new int[3]; long end = System.nanoTime() + 8_000_000_000L;
                        while (System.nanoTime() < end) for (var r : c.poll(Duration.ofMillis(300))) got[r.partition()]++;
                        System.out.printf("%d번이 맡은 그룹 %-9s 조각 0에서 %2d개, 조각 1에서 %2d개, 조각 2에서 %2d개%n", b, group, got[0], got[1], got[2]); c.close(CloseOptions.timeout(Duration.ZERO)); } }
            }
            case "reach" -> { for (String one : AT.split(",")) { var h = one.split(":"); long t = System.nanoTime(); String how;
                try (var s = new java.net.Socket()) { s.connect(new java.net.InetSocketAddress(h[0], Integer.parseInt(h[1])), 2000); how = "닿음"; } catch (Exception e) { how = why(e); }
                System.out.printf("%s  %s%n", one, how); } }
        }
    }
}
