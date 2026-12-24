package ch39;

import static lab.Lab.*;

import java.nio.file.*;
import java.util.*;
import lab.*;

/** 손님 표를 통째로 옮길 때, 한 건짜리 변환 세 개를 거치면 무엇이 남는지 봐요. 지운 손님에서 두 번 걸려요. */
public class Masked {
    static final String[] WAYS = {"변환 없음", "변환 세 개", "빈 값은 가리지 않고 통과", "지움을 진짜 빈 값으로"};

    public static void main(String[] args) throws Exception {
        String full = Files.readString(Path.of("connect", "riders-connector.json"));
        String noMode = without(full, "delete.tombstone.handling.mode"), noGuard = without(without(noMode, "phone.predicate"), "phone.negate");
        String[] configs = {without(noGuard, "\"transforms\""), noGuard, noMode, full};
        for (int i = 0; i < 4; i++) try (var pg = new Pg("rider", "connect")) {
            int way = i; String topic = way > 0 ? topic("riders", 1) : exact(pg.schema + "." + pg.schema + ".rider", 1);   // 이 브로커는 토픽을 저절로 만들지 않아요
            pg.run("INSERT INTO rider VALUES ('U1', '민지', '010-1234-5678')");
            Connect.call("PUT", "/connectors/" + pg.schema + "/config", configs[way].replace("SCHEMA", pg.schema).replace("PG_PORT", System.getenv("PG_PORT")).replace("TOPIC", topic)); Connect.running(pg.schema);
            await(40, "처음 있던 줄", () -> all(topic).size() == 1); pg.run("UPDATE rider SET name = '지민' WHERE rider_id = 'U1'"); pg.run("DELETE FROM rider WHERE rider_id = 'U1'");
            await(20, "모두", () -> way == 1 ? Connect.status(pg.schema).contains("FAILED") : all(topic).size() >= (way == 0 ? 4 : 3)); Thread.sleep(300);
            say("[%s] 커넥터 / 일감 %s", WAYS[way], Connect.status(pg.schema));
            for (var r : all(topic)) say("  %s", r.value() == null ? "진짜 빈 값" : r.value().equals("null") ? "글자 null(4바이트)" : r.value().replaceAll(",\"source\":\\{.*", "…"));
            Connect.delete(pg.schema);
            await(30, "슬롯 놓기", () -> pg.number("SELECT count(*) FROM pg_replication_slots WHERE slot_name = ? AND active", pg.schema) == 0);
            pg.rows("SELECT pg_drop_replication_slot(?)", pg.schema); pg.run("DROP PUBLICATION " + pg.schema);
        }
    }
    /** 설정에서 그 이름이 든 줄을 빼요. */
    static String without(String json, String name) { return json.lines().filter(l -> !l.contains(name)).reduce("", (a, l) -> a + l + "\n"); }
}
