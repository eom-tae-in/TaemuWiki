import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;

/** 어떤 버전의 kafka-clients와도 돌아가게, 옛날부터 있던 것만 써요. 보내고 다시 읽어 봐요. */
public class OldClient {
    public static void main(String[] args) throws Exception {
        String bs = args[0], topic = args[1], version = org.apache.kafka.common.utils.AppInfoParser.getVersion();
        Map<String, Object> at = new HashMap<>();
        at.put("bootstrap.servers", bs); at.put("max.block.ms", 8000); at.put("request.timeout.ms", 5000);
        String sent, read;
        try (KafkaProducer<String, String> p = new KafkaProducer<>(at, new StringSerializer(), new StringSerializer())) {
            sent = "됨, 오프셋 " + p.send(new ProducerRecord<>(topic, 0, "A:R1", version)).get(10, TimeUnit.SECONDS).offset();
        } catch (Exception e) { sent = why(e); }
        at.clear(); at.put("bootstrap.servers", bs); at.put("request.timeout.ms", 5000); at.put("default.api.timeout.ms", 6000);
        try (KafkaConsumer<String, String> c = new KafkaConsumer<>(at, new StringDeserializer(), new StringDeserializer())) {
            TopicPartition tp = new TopicPartition(topic, 0);
            c.assign(Collections.singletonList(tp)); c.seekToBeginning(Collections.singletonList(tp));
            int n = 0; for (int i = 0; i < 20 && n == 0; i++) n = poll(c).count();
            read = n > 0 ? "됨" : "0건";
        } catch (Exception e) { read = why(e); }
        System.out.println("클라이언트 " + version + "  보내기: " + sent + "  읽기: " + read);
    }
    /** 읽는 메서드의 모양이 2.0에서 바뀌고 4.0에서 옛것이 없어졌어요. 있는 쪽을 불러요. */
    static ConsumerRecords<?, ?> poll(KafkaConsumer<String, String> c) throws Exception {
        try { return (ConsumerRecords<?, ?>) KafkaConsumer.class.getMethod("poll", java.time.Duration.class).invoke(c, java.time.Duration.ofMillis(300)); }
        catch (NoSuchMethodException old) { return (ConsumerRecords<?, ?>) KafkaConsumer.class.getMethod("poll", long.class).invoke(c, 300L); }
    }
    static String why(Throwable e) { while ((e instanceof ExecutionException || e instanceof java.lang.reflect.InvocationTargetException) && e.getCause() != null) e = e.getCause(); return e.getClass().getSimpleName(); }
}
