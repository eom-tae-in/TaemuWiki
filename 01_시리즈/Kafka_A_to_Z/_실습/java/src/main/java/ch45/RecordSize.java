package ch45;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.kafka.clients.producer.*;

/** 반납 사건 한 건이 디스크에서 몇 바이트인지 재요. 같은 사건도 묶는 방법과 압축에 따라 크기가 달라요. */
public class RecordSize {
    static final int N = 2000;

    static ProducerRecord<String, String> event(String topic, int i) {
        var r = new Random(i);
        String value = """
            {"eventId":"%s","eventType":"RideReturned","schemaVersion":3,"occurredAt":"2026-12-24T%02d:%02d:%02d.%03dZ",\
            "tenantId":"seoul","rideId":"R%07d","userId":"U%06d","bikeId":"B%05d","fromStation":"ST-%04d","toStation":"ST-%04d",\
            "startedAt":"2026-12-24T%02d:%02d:00.000Z","seconds":%d,"meters":%d,"returnedBy":"USER"}""".formatted(new UUID(r.nextLong(), r.nextLong()), r.nextInt(24), r.nextInt(60), r.nextInt(60), r.nextInt(1000),
                i, r.nextInt(300000), r.nextInt(40000), r.nextInt(2700), r.nextInt(2700), r.nextInt(24), r.nextInt(60), r.nextInt(7200), r.nextInt(20000));
        var record = new ProducerRecord<>(topic, 0, "seoul:R%07d".formatted(i), value);
        record.headers().add("traceparent", "00-%016x%016x-%016x-01".formatted(r.nextLong(), r.nextLong(), r.nextLong()).getBytes());
        return record;
    }
    static int bytes(String s) { return s.getBytes(StandardCharsets.UTF_8).length; }

    public static void main(String[] args) throws Exception {
        var one = event("t", 1); int key = bytes(one.key()), value = bytes(one.value()), header = 0;
        for (var h : one.headers()) header += bytes(h.key()) + h.value().length;
        say("한 건의 속: 키 %d + 값 %d + 헤더 %d = %d바이트%n", key, value, header, key + value + header);
        say("%s%s%s", wide("보낸 방법", 26), wide("한 건의 크기", 15), "초마다 1,000건이면 하루에");
        for (String[] way : new String[][] {{"한 건씩, 압축 없음", "none", "0"}, {"묶어서, 압축 없음", "none", "100"}, {"묶어서, snappy", "snappy", "100"}, {"묶어서, lz4", "lz4", "100"}, {"묶어서, gzip", "gzip", "100"}, {"묶어서, zstd", "zstd", "100"}, {"한 건씩, zstd", "zstd", "0"}}) {
            String topic = topic("size", 1);
            // #region send
            try (var p = producer("compression.type", way[1],
                    "linger.ms", way[2], "batch.size", 65536)) {
                for (int i = 0; i < N; i++) {
                    var sent = p.send(event(topic, i));
                    if (way[2].equals("0")) sent.get();          // 한 건씩: 답을 받고 다음 것을 보내요
                }
            }
            double each = size(topic, 0) / (double) N;           // 브로커의 디스크에 있는 바이트 ÷ 건수
            // #endregion
            say("%s%s%.1fGB", wide(way[0], 26), wide("%.0f바이트".formatted(each), 15), each * 1000 * 86400 / 1e9);
        }
    }
}
