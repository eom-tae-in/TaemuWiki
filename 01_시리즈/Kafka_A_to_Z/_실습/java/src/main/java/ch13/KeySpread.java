package ch13;

import static lab.Lab.*;

import java.util.*;
import java.util.function.IntFunction;
import org.apache.kafka.clients.producer.*;

/** 반납 1,000건(A 지역 90%)을 네 가지 키로 보내 파티션마다 몇 건인지 세요. */
public class KeySpread {
    public static void main(String[] args) throws Exception {
        var random = new Random(6);
        var returns = new ArrayList<String[]>();
        for (int i = 0; i < 1000; i++) returns.add(new String[] {random.nextInt(10) < 9 ? "A" : "B", "B" + random.nextInt(200), "R" + i});
        show("대여  A:R1", i -> returns.get(i)[0] + ":" + returns.get(i)[2]);
        show("자전거 A:B17", i -> returns.get(i)[0] + ":" + returns.get(i)[1]);
        show("지역  A", i -> returns.get(i)[0]);
        show("키 없음", i -> null);
    }

    static void show(String name, IntFunction<String> key) throws Exception {
        String topic = topic("spread", 6);
        try (var producer = producer()) { for (int i = 0; i < 1000; i++) producer.send(new ProducerRecord<>(topic, key.apply(i), "x".repeat(200))); }
        var count = new ArrayList<Long>(); for (int p = 0; p < 6; p++) count.add(end(topic, p));
        say("%s → %s", name, count);
    }
}
