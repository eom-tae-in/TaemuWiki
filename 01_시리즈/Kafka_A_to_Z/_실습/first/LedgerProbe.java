import java.nio.file.*;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;

public class LedgerProbe {
    static final String TOPIC = "lab06-returns";
    static final TopicPartition TP = new TopicPartition(TOPIC, 0);

    static KafkaConsumer<String,String> open(String bs, String group) {
        var props = new Properties();
        props.put("bootstrap.servers", bs);
        props.put("group.id", group);
        props.put("enable.auto.commit", "false");
        props.put("auto.offset.reset", "earliest");
        props.put("max.poll.records", "1");
        props.put("allow.auto.create.topics", "false");
        var c = new KafkaConsumer<String,String>(props,
                new StringDeserializer(), new StringDeserializer());
        c.assign(List.of(TP));
        return c;
    }

    static ConsumerRecords<String,String> one(KafkaConsumer<String,String> c, long offset) {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 20_000_000_000L) {
            var batch = c.poll(Duration.ofMillis(300));
            if (batch.isEmpty()) continue;
            var r = batch.iterator().next();
            if (batch.count() != 1 || r.offset() != offset || !"A:R1".equals(r.key()))
                throw new AssertionError("unexpected input");
            return batch;
        }
        throw new AssertionError("poll timed out at " + offset);
    }

    static int scalar(Connection db, String sql) throws SQLException {
        try (var s = db.createStatement(); var rs = s.executeQuery(sql)) {
            if (!rs.next()) throw new SQLException("no row");
            return rs.getInt(1);
        }
    }

    static void init(String url) throws SQLException {
        try (var db = DriverManager.getConnection(url); var s = db.createStatement()) {
            s.execute("CREATE TABLE receipt(event_id TEXT PRIMARY KEY, body TEXT NOT NULL)");
            s.execute("CREATE TABLE payout(ride TEXT PRIMARY KEY, points INTEGER NOT NULL)");
            s.execute("CREATE TABLE bad_payout(points INTEGER NOT NULL)");
            s.execute("CREATE TABLE conflict_log(src_offset INTEGER PRIMARY KEY, body TEXT NOT NULL)");
        }
    }

    static String apply(String url, ConsumerRecord<String,String> r, boolean guard)
            throws SQLException {
        String[] v = r.value().split(",", -1);
        if (v.length != 2 || v[0].isBlank()) throw new IllegalArgumentException();
        int points = Integer.parseInt(v[1]);
        String body = r.key() + "|" + r.value();
        try (var db = DriverManager.getConnection(url)) {
            db.setAutoCommit(false);
            try {
                String result;
                if (!guard) {
                    try (var s = db.prepareStatement("INSERT INTO bad_payout VALUES (?)")) {
                        s.setInt(1, points);
                        s.executeUpdate();
                    }
                    result = "PAID_WITHOUT_GUARD";
                } else {
                    String old = null;
                    try (var s = db.prepareStatement("SELECT body FROM receipt WHERE event_id=?")) {
                        s.setString(1, v[0]);
                        try (var rs = s.executeQuery()) {
                            if (rs.next()) old = rs.getString(1);
                        }
                    }
                    if (old != null && old.equals(body)) {
                        result = "REPLAY";
                    } else if (old != null || points != 200) {
                        try (var s = db.prepareStatement(
                                "INSERT INTO conflict_log VALUES (?,?) ON CONFLICT(src_offset) DO NOTHING")) {
                            s.setLong(1, r.offset());
                            s.setString(2, body);
                            s.executeUpdate();
                        }
                        result = "CONFLICT";
                    } else {
                        try (var s = db.prepareStatement("INSERT INTO receipt VALUES (?,?)")) {
                            s.setString(1, v[0]);
                            s.setString(2, body);
                            s.executeUpdate();
                        }
                        try (var s = db.prepareStatement(
                                "INSERT INTO payout VALUES (?,?) ON CONFLICT(ride) DO NOTHING")) {
                            s.setString(1, r.key());
                            s.setInt(2, points);
                            result = s.executeUpdate() == 1 ? "APPLIED" : "SAME_GRANT";
                        }
                    }
                }
                db.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                db.rollback();
                throw ex;
            }
        }
    }

    static long committed(KafkaConsumer<String,String> c) {
        return c.committed(Set.of(TP)).get(TP).offset();
    }

    static void experiment(String bs, String mode) throws Exception {
        String group = "lab06-" + mode + "-" + UUID.randomUUID();
        Path file = Files.createTempFile("lab06-" + mode + "-", ".db");
        String url = "jdbc:sqlite:" + file.toAbsolutePath();
        init(url);
        boolean early = mode.equals("early");
        boolean safe = mode.equals("safe");
        var results = new ArrayList<String>();
        try (var c = open(bs, group)) {
            c.seek(TP, 0L);
            c.commitSync(Map.of(TP, new OffsetAndMetadata(0L)));
            var first = one(c, 0);
            // #region boundary
            if (early) c.commitSync(first.nextOffsets());
            else results.add(apply(url, first.iterator().next(), safe));
            // #endregion
            if (c.position(TP) != 1 || committed(c) != (early ? 1 : 0))
                throw new AssertionError("first boundary");
        }
        try (var c = open(bs, group)) {
            long resume = c.position(TP);
            if (resume != (early ? 1 : 0)) throw new AssertionError("resume");
            if (!early) {
                int count = safe ? 3 : 1;
                for (long i = 0; i < count; i++) {
                    var batch = one(c, i);
                    results.add(apply(url, batch.iterator().next(), safe));
                    c.commitSync(batch.nextOffsets());
                }
            }
            try (var db = DriverManager.getConnection(url)) {
                int balance = 1000 + scalar(db, "SELECT COALESCE(SUM(points),0) FROM payout")
                        + scalar(db, "SELECT COALESCE(SUM(points),0) FROM bad_payout");
                int known = scalar(db, "SELECT COUNT(*) FROM receipt");
                int grants = scalar(db, "SELECT COUNT(*) FROM payout");
                int conflicts = scalar(db, "SELECT COUNT(*) FROM conflict_log");
                long next = committed(c);
                System.out.printf("%s resume=%d next=%d balance=%d %s%n",
                        mode, resume, next, balance, results);
                if (balance != (early ? 1000 : safe ? 1200 : 1400)
                        || next != (safe ? 3 : 1)
                        || known != (safe ? 2 : 0) || grants != (safe ? 1 : 0)
                        || conflicts != (safe ? 1 : 0)) throw new AssertionError(mode);
                if (safe && !results.equals(List.of(
                        "APPLIED","REPLAY","SAME_GRANT","CONFLICT")))
                    throw new AssertionError(results);
            }
        }
        Files.delete(file);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !args[0].matches("127[.]0[.]0[.]1:[0-9]+"))
            throw new IllegalArgumentException("local lab endpoint only");
        for (String mode : List.of("early", "naive", "safe")) experiment(args[0], mode);
    }
}
