package ch39;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import lab.*;

/** 26장처럼 20통을 보내고 일꾼을 죽여요. 일꾼 설정에 exactly.once.source.support가 있으면 몇 줄일까요? 인자: 이 일꾼의 설정 이름 */
public class CdcOnce {
    public static void main(String[] args) throws Exception {
        String topic = topic("cdc", 1);
        try (var pg = new Pg("once", "returns")) {
            Connect.create(pg.schema, "outbox-connector.json", pg);
            for (int i = 1; i <= 20; i++) letter(pg, topic, i);
            await(40, "스무 통", () -> seen(topic, "read_committed").size() == 20);
            Connect.kill(); for (int i = 21; i <= 25; i++) letter(pg, topic, i);
            await(30, "슬롯이 비는 것", () -> pg.rows("SELECT active FROM pg_replication_slots WHERE slot_name = ?", pg.schema).equals(List.of("false")));
            Connect.boot(); Connect.running(pg.schema);
            await(60, "스물다섯 통", () -> new HashSet<>(seen(topic, "read_committed")).size() == 25); Thread.sleep(1500);
            var got = seen(topic, "read_committed");
            say("%s토픽 %d줄, 서로 다른 사건 %d건, 두 번 나온 사건 %d건, 로그 끝 %d", wide("[" + args[0] + "]", 14), got.size(), new HashSet<>(got).size(), got.size() - new HashSet<>(got).size(), end(topic, 0));
            Connect.delete(pg.schema);
            await(30, "슬롯 놓기", () -> pg.number("SELECT count(*) FROM pg_replication_slots WHERE slot_name = ? AND active", pg.schema) == 0);
            pg.rows("SELECT pg_drop_replication_slot(?)", pg.schema); pg.run("DROP PUBLICATION " + pg.schema);
        }
    }
    static void letter(Pg pg, String topic, int i) throws Exception { pg.tx(db -> { Returns.put(db, topic, "E" + i, "A:R" + i, "E" + i); return null; }); }
    static List<String> seen(String topic, String isolation) { return all(topic, "isolation.level", isolation).stream().map(r -> new String(r.headers().lastHeader("id").value(), StandardCharsets.UTF_8)).collect(Collectors.toList()); }
}
