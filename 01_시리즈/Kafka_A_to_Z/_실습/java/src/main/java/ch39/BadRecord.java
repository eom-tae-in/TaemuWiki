package ch39;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import lab.*;

/** 세 건 가운데 둘째가 못 읽는 값이에요. 커넥터의 설정 세 가지로 견줘요. */
public class BadRecord {
    // #region settings
    static final Map<String, String> WAYS = new LinkedHashMap<>();
    static {
        WAYS.put("기본값", "");
        WAYS.put("모두 참기만", """
            "errors.tolerance": "all",""");
        WAYS.put("참고, 격리하기", """
            "errors.tolerance": "all",
            "errors.deadletterqueue.topic.name": "DLQ",
            "errors.deadletterqueue.topic.replication.factor": "1",
            "errors.deadletterqueue.context.headers.enable": "true",""");
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (var way : WAYS.entrySet()) {
            String topic = topic("payout", 1), dlq = topic("payout-dlq", 1), name = group("bad");
            try (var pg = new Pg("bad", "connect"); var p = producer()) {
                send(p, topic, 0, "A:R1", ToTable.withSchema("E1", "R1", 200)); send(p, topic, 0, "A:R2", "{\"event_id\": \"E2\", \"poi"); send(p, topic, 0, "A:R3", ToTable.withSchema("E3", "R3", 200));
                Connect.put(name, "payout-sink.json", "\"tasks.max\"", way.getValue().replace("DLQ", dlq) + "\"tasks.max\"", "TOPIC", topic, "SCHEMA", pg.schema, "PORT", System.getenv("PG_PORT"), "PKMODE", "none", "MODE", "insert");
                await(40, "끝까지", () -> way.getValue().isEmpty() ? Connect.status(name).contains("FAILED") : pg.number("SELECT count(*) FROM payout_view WHERE event_id = 'E3'") == 1);
                Thread.sleep(300);
                say("[%s]", way.getKey()); say("  커넥터 / 일감 %s, 표에 있는 것 %s, 격리 %d건", Connect.status(name), pg.rows("SELECT event_id FROM payout_view ORDER BY 1"), all(dlq).size());
                if (way.getValue().isEmpty()) {
                    Connect.call("POST", "/connectors/" + name + "/restart?includeTasks=true&onlyFailed=true", null); Thread.sleep(500);
                    await(20, "다시 실패", () -> Connect.status(name).contains("FAILED")); say("  실패한 일감을 다시 켜면 %s, 표에 있는 것 %s", Connect.status(name), pg.rows("SELECT event_id FROM payout_view ORDER BY 1"));
                }
                for (var r : all(dlq)) { say("  격리된 값 %s", r.value()); for (var h : r.headers()) if (h.key().matches(".*(topic|offset|stage|class.name|exception.message)$")) { String v = new String(h.value(), StandardCharsets.UTF_8); say("    %s %s", wide(h.key().replace("__connect.errors.", ""), 20), v.length() > 50 ? v.substring(0, 50) + "…" : v.replaceAll("lab06-payout-[0-9a-f]+", "lab06-payout")); } }
                Connect.delete(name);
            }
        }
    }
}
