package ch05;

import static lab.Lab.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** 종이로 계산한 바이트와 실제로 쓰는 바이트를 견줘요. 지도 응답 한 건과, 하루치 반납 사건 90,000건이에요. */
public class RealBytes {
    static final Random random = new Random(5);

    // #region station
    static String station(int i) {
        return """
            {"station_id":"ST-%05d","name":"합성 대여소 %d번","lat":%.6f,"lon":%.6f,\
            "available":%d,"observed_at":"2026-12-24T08:%02d:%02dZ","source_version":%d}""".formatted(
            i, i, 37.4 + random.nextDouble() * 0.3, 126.8 + random.nextDouble() * 0.4,
            random.nextInt(20), random.nextInt(60), random.nextInt(60), 1000 + random.nextInt(9000));
    }
    static byte[] gzip(byte[] raw) throws Exception {
        var out = new ByteArrayOutputStream();
        try (var z = new GZIPOutputStream(out)) { z.write(raw); }
        return out.toByteArray();
    }
    // #endregion

    static void mapAnswer() throws Exception {
        say("[지도 응답 한 건]");
        say("대여소   글자 수   UTF-8 바이트   gzip 뒤   대여소 하나당");
        for (int n : new int[]{1, 20, 100, 300}) {
            var all = new StringJoiner(",", "{\"stations\":[", "]}");
            for (int i = 0; i < n; i++) all.add(station(i));
            byte[] raw = all.toString().getBytes(StandardCharsets.UTF_8), small = gzip(raw);
            say("%5d   %,7d   %,11d   %,7d   %,8d", n, all.length(), raw.length, small.length, small.length / n);
        }
    }

    /** 장치가 보낸 원문까지 넣어 꼭 800바이트가 되게 만든 반납 사건이에요. */
    static String event(int i) {
        String head = "{\"schema\":1,\"tenant\":\"A\",\"ride\":\"R%06d\",\"bike\":\"B%05d\",\"returned_at\":\"2026-12-24T08:00:00Z\",\"device_raw\":\"".formatted(i, i % 20_000);
        byte[] noise = new byte[600]; random.nextBytes(noise);
        String raw = Base64.getEncoder().encodeToString(noise);
        return head + raw.substring(0, 800 - head.length() - 2) + "\"}";
    }

    static void oneDay() throws Exception {
        try (var c = open()) {
            // #region table
            script(c, """
                DROP TABLE IF EXISTS return_events;
                CREATE TABLE return_events (
                  event_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
                  tenant text NOT NULL, ride text NOT NULL,
                  returned_at timestamptz NOT NULL, body text NOT NULL);
                CREATE INDEX by_time ON return_events (tenant, returned_at);
                CREATE UNIQUE INDEX by_ride ON return_events (tenant, ride);""");
            // #endregion
            script(c, "CHECKPOINT");
            String before = one(c, "SELECT pg_current_wal_lsn()::text");
            c.setAutoCommit(false);
            try (var s = c.prepareStatement("INSERT INTO return_events(tenant, ride, body, returned_at) VALUES ('A', ?, ?, ?)")) {
                var dawn = OffsetDateTime.parse("2026-12-24T00:00:00Z");
                for (int i = 1; i <= 90_000; i++) {
                    String e = event(i); check(e.getBytes(StandardCharsets.UTF_8).length == 800, "800바이트가 아니에요");
                    s.setString(1, "R%06d".formatted(i)); s.setString(2, e);
                    s.setObject(3, dawn.plusNanos(i * 960_000_000L)); s.addBatch();   // 86,400초에 고르게
                    if (i % 1000 == 0) { s.executeBatch(); c.commit(); }
                }
            }
            c.setAutoCommit(true);
            say("[반납 사건 하루치 90,000건]");
            line("본문만 (90,000 × 800)", 72_000_000);
            line("표", one(c, "SELECT pg_table_size('return_events')"));
            line("인덱스 셋", one(c, "SELECT pg_indexes_size('return_events')"));
            line("WAL(변경 기록)", one(c, "SELECT pg_wal_lsn_diff(pg_current_wal_lsn(), ?::pg_lsn)::bigint", before));
        }
    }
    static void line(String name, long bytes) { say("%-18s %,13d바이트   본문의 %.2f배", name, bytes, bytes / 72_000_000.0); }

    public static void main(String[] a) throws Exception { mapAnswer(); oneDay(); }
}
