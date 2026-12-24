package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import java.sql.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 지급 사건을 지역마다 더해요. 한 지급은 (지역, 대여, 규칙) 한 칸이에요. 원장 DB의 합계와 맞춰 봐요. */
public class SumPoints {
    // #region sums
    /** 온 줄의 점수를 그대로 더해요. */
    static void fromLines(KStream<String, String> grants) {
        grants.groupBy((grant, points) -> CountRides.region(grant))
              .aggregate(() -> 0L,
                      (region, points, sum) -> sum + Long.parseLong(points),
                      Materialized.with(Serdes.String(), Serdes.Long()))
              .toStream()
              .to("by-lines", Produced.with(Serdes.String(), Serdes.Long()));
    }
    /** 지급마다 한 칸인 표에서 더해요. 칸이 바뀌면 옛 값을 빼고 새 값을 더해요. */
    static void fromCells(KTable<String, String> grants) {
        grants.groupBy((grant, points) ->
                      KeyValue.pair(CountRides.region(grant), points))
              .aggregate(() -> 0L,
                      (region, points, sum) -> sum + Long.parseLong(points), // 새 값
                      (region, points, sum) -> sum - Long.parseLong(points), // 옛 값
                      Materialized.with(Serdes.String(), Serdes.Long()))
              .toStream()
              .to("by-cells", Produced.with(Serdes.String(), Serdes.Long()));
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        var b = new StreamsBuilder();
        KStream<String, String> grants = b.stream("grants");
        fromLines(grants); fromCells(grants.toTable());
        try (var d = driver(b.build()); var db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            // #region ledger
            db.createStatement().execute("""
                CREATE TABLE grants(tenant TEXT, ride TEXT, rule TEXT, points INT,
                                    PRIMARY KEY (tenant, ride, rule))""");
            var save = db.prepareStatement("""
                INSERT INTO grants VALUES (?, ?, ?, ?)
                ON CONFLICT DO UPDATE SET points = excluded.points""");
            // #endregion
            var in = in(d, "grants");
            say("%s%s%s%s", wide("지급 토픽에 온 것", 34), wide("줄을 더함", 12), wide("칸을 더함", 12), "원장의 합계");
            Object[][] steps = {{"A:R1:RETURN", "200", "첫 지급"}, {"A:R1:RETURN", "200", "다시 보냄"}, {"A:R1:WEEKEND", "50", "다른 규칙"},
                {"A:R1:RETURN", "150", "정정"}, {"A:R1:WEEKEND", null, "취소"}};
            var lines = d.createOutputTopic("by-lines", new org.apache.kafka.common.serialization.StringDeserializer(), new org.apache.kafka.common.serialization.LongDeserializer());
            var cells = d.createOutputTopic("by-cells", new org.apache.kafka.common.serialization.StringDeserializer(), new org.apache.kafka.common.serialization.LongDeserializer());
            Long byLines = null, byCells = null;
            for (var s : steps) {
                String key = (String) s[0], points = (String) s[1]; in.pipeInput(key, points);
                var id = key.split(":");
                if (points == null) try (var del = db.prepareStatement("DELETE FROM grants WHERE tenant=? AND ride=? AND rule=?")) { for (int i = 0; i < 3; i++) del.setString(i + 1, id[i]); del.executeUpdate(); }
                else { for (int i = 0; i < 3; i++) save.setString(i + 1, id[i]); save.setInt(4, Integer.parseInt(points)); save.executeUpdate(); }
                for (long v : lines.readValuesToList()) byLines = v;
                for (long v : cells.readValuesToList()) byCells = v;
                // #region sum
                var r = db.createStatement().executeQuery(
                        "SELECT sum(points) FROM grants WHERE tenant = 'A'");
                // #endregion
                r.next();
                say("%s%s%s%d", wide(String.format("%s %s", wide(key + " " + (points == null ? "빈 값" : points), 21), s[2]), 34), wide(byLines, 12), wide(byCells, 12), r.getLong(1));
            }
        }
    }
}
