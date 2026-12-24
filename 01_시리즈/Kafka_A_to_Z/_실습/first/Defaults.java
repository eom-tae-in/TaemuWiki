import java.util.*;
import org.apache.kafka.common.config.ConfigDef;

/** 이 배포본의 설정 이름과 기본값을 모두 적어요.   java -cp "$KAFKA_HOME/libs/*" first/Defaults.java */
public class Defaults {
    public static void main(String[] args) throws Exception {
        dump("producer", "org.apache.kafka.clients.producer.ProducerConfig.configDef()");
        dump("consumer", "org.apache.kafka.clients.consumer.ConsumerConfig.configDef()");
        dump("broker", "org.apache.kafka.server.config.AbstractKafkaConfig.CONFIG_DEF", "kafka.server.KafkaConfig.configDef()");
        dump("topic", "org.apache.kafka.storage.internals.log.LogConfig.configDefCopy()");
        dump("streams", "org.apache.kafka.streams.StreamsConfig.configDef()");
        dump("connect", "org.apache.kafka.connect.runtime.distributed.DistributedConfig.config(Crypto)");
    }
    static void dump(String kind, String... places) throws Exception {
        for (String place : places) {
            int dot = place.lastIndexOf('.'); String member = place.substring(dot + 1);
            try {
                var type = Class.forName(place.substring(0, dot)); Object def;
                if (member.endsWith("(Crypto)")) {
                    var crypto = Class.forName(place.substring(0, place.lastIndexOf('.', dot - 1)) + ".Crypto"); var one = crypto.getDeclaredField("SYSTEM"); one.setAccessible(true);
                    var m = type.getDeclaredMethod("config", crypto); m.setAccessible(true); def = m.invoke(null, one.get(null));
                } else if (member.endsWith("()")) { var m = type.getDeclaredMethod(member.replace("()", "")); m.setAccessible(true); def = m.invoke(null); }
                else { var f = type.getDeclaredField(member); f.setAccessible(true); def = f.get(null); }
                for (var k : new TreeMap<>(((ConfigDef) def).configKeys()).values())
                    System.out.println(kind + "\t" + k.name + "\t" + (k.hasDefault() ? show(k.defaultValue) : "(꼭 적어야 함)"));
                return;
            } catch (ClassNotFoundException | NoSuchMethodException | NoSuchFieldException next) { /* 판마다 자리가 달라요 */ }
        }
        throw new IllegalStateException(kind + "의 설정을 못 찾았어요");
    }
    static String show(Object v) {
        if (v instanceof Class<?> c) return c.getName();
        if (v instanceof List<?> l) return l.stream().map(x -> x instanceof Class<?> c ? c.getSimpleName() : String.valueOf(x)).toList().toString();
        return v == null ? "없음" : String.valueOf(v).isEmpty() ? "빈 값" : String.valueOf(v);
    }
}
