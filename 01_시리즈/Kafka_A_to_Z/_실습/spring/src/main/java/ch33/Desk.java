package ch33;

import static lab.Pg.*;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import lab.Pg;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.support.KafkaHeaders;

/** 격리 창구. 격리 토픽의 사본을 장부에 적고, 미리 보고, 사람이 정한 대로 다시 넣거나 닫아요. */
public class Desk {
    public static final String ORIGIN = "x-origin";
    final Pg pg;
    Desk(Pg pg) { this.pg = pg; }

    // #region collect
    /** 격리 토픽에서 온 한 건. 같은 자리에서 또 왔으면 줄을 늘리지 않고 횟수만 더해요. */
    void collect(ConsumerRecord<String, String> r) throws Exception {
        String origin = origin(r),
               why = text(r, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN);
        pg.run("""
            INSERT INTO quarantine(origin, consumer, record_key, body, reason)
            VALUES (?, ?, ?, ?, ?) ON CONFLICT (origin, consumer) DO UPDATE
            SET state = 'OPEN', failed = quarantine.failed + 1""",
            origin, text(r, KafkaHeaders.DLT_ORIGINAL_CONSUMER_GROUP),
            r.key(), r.value(), why.substring(why.lastIndexOf('$') + 1));
    }

    /** 처음 있던 자리. 다시 넣은 것이 또 실패해도 이 값은 바뀌지 않아요. */
    static String origin(ConsumerRecord<?, ?> r) {
        if (r.headers().lastHeader(ORIGIN) != null) return text(r, ORIGIN);
        return text(r, KafkaHeaders.DLT_ORIGINAL_TOPIC)
                + "-" + number(r, KafkaHeaders.DLT_ORIGINAL_PARTITION)
                + "@" + number(r, KafkaHeaders.DLT_ORIGINAL_OFFSET);
    }
    // #endregion

    // #region send
    interface Send {
        void to(String key, String body, String origin) throws Exception;
    }

    /** 다시 넣기. OPEN인 것만, 정한 건수까지만, 정한 간격으로. */
    int replay(List<Long> tickets, int limit, String who, Send send)
            throws Exception {
        int sent = 0;
        for (long t : tickets) {
            if (sent == limit) break;
            if (pg.run("""
                UPDATE quarantine SET state = 'SENT'
                WHERE ticket = ? AND state = 'OPEN'""", t) == 0) continue;
            String[] row = pg.rows("""
                SELECT record_key || '|' || body || '|' || origin
                FROM quarantine WHERE ticket = ?""", t).get(0).split("\\|");
            send.to(row[0], row[1], row[2]);          // 답까지 확인해요
            log(t, who, "다시 넣음 " + row[1]);
            sent++;
        }
        return sent;
    }
    // #endregion

    // #region fix
    /** 값을 고쳐서 넣기. 원본은 그대로 두고, 고친 값과 승인한 사람을 이력에 남겨요. */
    void replayFixed(long ticket, String fixed, String who, String approvedBy,
            Send send) throws Exception {
        if (who.equals(approvedBy))
            throw new IllegalArgumentException("다른 사람이 승인해요");
        if (pg.run("""
            UPDATE quarantine SET state = 'SENT'
            WHERE ticket = ? AND state = 'OPEN'""", ticket) == 0) return;
        String[] row = pg.rows("""
            SELECT record_key || '|' || origin
            FROM quarantine WHERE ticket = ?""", ticket).get(0).split("\\|");
        send.to(row[0], fixed, row[1]);
        log(ticket, who + ", 승인 " + approvedBy, "고쳐서 넣음 " + fixed);
    }
    // #endregion

    // #region close
    /** 다시 넣지 않고 닫아요. 까닭과 정한 사람을 남겨요. */
    void close(long ticket, String who, String why) throws Exception {
        pg.run("UPDATE quarantine SET state = 'CLOSED' WHERE ticket = ?", ticket);
        log(ticket, who, "닫음: " + why);
    }
    // #endregion

    void log(long ticket, String who, String did) throws Exception { pg.run("INSERT INTO quarantine_log(ticket, who, did) VALUES (?, ?, ?)", ticket, who, did); }

    static String text(ConsumerRecord<?, ?> r, String name) { return new String(r.headers().lastHeader(name).value(), StandardCharsets.UTF_8); }
    static long number(ConsumerRecord<?, ?> r, String name) { var b = ByteBuffer.wrap(r.headers().lastHeader(name).value()); return b.remaining() == 4 ? b.getInt() : b.getLong(); }
}
