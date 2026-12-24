package moduta;

import static moduta.Db.must;

import java.util.*;
import org.apache.kafka.clients.producer.*;

/** 대여 100건의 이벤트(400글자쯤)를 셋씩 보내요. 키가 있을 때와 없을 때 같은 대여가 한 파티션에 모이나요? */
class KeyOrder {
    public static void main(String[] args) throws Exception {
        for (boolean keyed : new boolean[]{false, true}) {
            var topic = Topic.fresh("keys", 6);
            try (var p = Topic.producer("linger.ms", 0)) {
                for (int v = 1; v <= 3; v++) { for (int r = 0; r < 100; r++) p.send(new ProducerRecord<>(topic.name, keyed ? "R" + r : null, "R" + r + ":" + v + ":" + " ".repeat(400))); p.flush(); }
            }
            var where = new HashMap<String, Set<Integer>>(); topic.all().forEach(r -> where.computeIfAbsent(r.value().split(":")[0], k -> new HashSet<>()).add(r.partition()));
            long split = where.values().stream().filter(s -> s.size() > 1).count();
            System.out.printf("%s: 대여 100건 가운데 여러 파티션에 흩어진 것 %s%n", keyed ? "키를 대여 번호로" : "키 없이", split + "건"); must(keyed == (split == 0), "예상과 달라요 " + split);
        }
    }
}
