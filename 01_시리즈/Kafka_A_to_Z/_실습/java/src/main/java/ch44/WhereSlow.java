package ch44;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.*;
import org.apache.kafka.clients.producer.KafkaProducer;

/** 보내기 한 번이 느릴 때, 브로커의 계기판은 그 시간을 다섯 칸으로 나눠 보여 줘요. 어느 칸이 늘었는지로 고칠 곳을 좁혀요. */
public class WhereSlow {
    // #region parts
    static final Map<String, String> PARTS = new LinkedHashMap<>();
    static {
        PARTS.put("RequestQueueTimeMs", "처리할 스레드를 기다림");
        PARTS.put("LocalTimeMs", "리더가 자기 로그에 적음");
        PARTS.put("RemoteTimeMs", "팔로워가 받아 가기를 기다림");
        PARTS.put("ResponseQueueTimeMs", "답을 보낼 차례를 기다림");
        PARTS.put("ResponseSendTimeMs", "답을 내보냄");
        PARTS.put("TotalTimeMs", "모두");
    }
    static String name(String part) { return "kafka.network:type=RequestMetrics,name=" + part + ",request=Produce"; }
    // #endregion

    static double[] sums(Jmx jmx) throws Exception {
        var out = new double[PARTS.size() + 1]; int i = 0;
        for (String part : PARTS.keySet()) out[i++] = jmx.number(name(part), "Mean") * jmx.number(name(part), "Count");
        out[i] = jmx.number(name("TotalTimeMs"), "Count"); return out;
    }
    static double[] phase(Jmx jmx, KafkaProducer<String, String> p, String topic, int n, int pause) throws Exception {
        var a = sums(jmx);
        for (int i = 0; i < n; i++) {
            if (pause == 0) { send(p, topic, 0, "A:R" + i, "E" + i); continue; }
            cluster("pause", "" + pause); var f = p.send(new org.apache.kafka.clients.producer.ProducerRecord<>(topic, 0, "A:R" + i, "E" + i));
            Thread.sleep(400); cluster("resume", "" + pause); f.get(20, TimeUnit.SECONDS);
        }
        Thread.sleep(300); var b = sums(jmx); int c = b.length - 1; var mean = new double[c];
        for (int i = 0; i < c; i++) mean[i] = (b[i] - a[i]) / (b[c] - a[c]);
        return mean;
    }

    public static void main(String[] args) throws Exception {
        String topic = placed("where", List.of(1, 2, 3), "min.insync.replicas=2");
        try (var jmx = Jmx.node(1); var p = producer("linger.ms", 0)) {
            for (int i = 0; i < 300; i++) send(p, topic, 0, "A:R" + i, "몸풀기");
            var calm = phase(jmx, p, topic, 500, 0); var slow = phase(jmx, p, topic, 10, 3);
            say("리더(1번 브로커)가 잰 보내기 한 번의 평균 시간, acks=all");
            say("%s%s%s", wide("", 32), wide("평소", 12), "3번이 0.5초쯤씩 얼 때"); int i = 0;
            for (String label : PARTS.values()) { say("%s%s%.1fms", wide(label, 32), wide("%.1fms".formatted(calm[i]), 12), slow[i]); i++; }
        }
    }
}
