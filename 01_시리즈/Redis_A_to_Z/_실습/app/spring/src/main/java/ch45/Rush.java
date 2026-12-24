package ch45;

import bike.outbox.OutboxRelay;
import lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static ch45.Street.*;
import static lab.Lab.*;

/** 자전거 20대에 손님 200명. 답을 자주 잃고, 다시 보내고, 도중에 Redis가 죽어요. 끝난 뒤 세 기록을 견줘요. */
public class Rush {
    static final int BIKES = 20, PEOPLE = 200, TURNS = 5;
    public static void main(String[] args) throws Exception {
        var seed = new StringBuilder("INSERT INTO bike VALUES "); for (int i = 1; i <= BIKES; i++) seed.append(i > 1 ? "," : "").append("('A','B").append(i).append("','AVAILABLE',7)");
        seed.append(";\nINSERT INTO rider VALUES "); for (int i = 1; i <= PEOPLE; i++) seed.append(i > 1 ? "," : "").append("('A','U").append(i).append("')");
        try (var st = new Street("rd45r", seed.toString())) {
            int[] port = {st.server("bike.relay.on=true", "bike.relay.every=50ms", "spring.main.sources="), st.server("spring.main.sources=")};
            var told = ConcurrentHashMap.<String>newKeySet(); var sent = new AtomicInteger(); var lost = new AtomicInteger(); var no = new AtomicInteger(); var backs = new AtomicInteger(); var gate = new Semaphore(16);
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int u = 1; u <= PEOPLE; u++) { String me = "U" + u; pool.submit(() -> { var r = new Random(me.hashCode());
                    for (int t = 0; t < TURNS; t++) {
                        // #region customer
                        String key = me + "-" + t, bike = "B" + (1 + r.nextInt(BIKES)); Said a;
                        do {
                            a = send(gate, port[r.nextInt(2)], me, key, bike, sent);
                            if (r.nextInt(100) < 30) { lost.incrementAndGet(); a = null; }   // 답을 잃었어요
                        } while (a == null || a.status() == 0 || a.status() >= 500);         // 같은 번호로 다시
                        // #endregion
                        if (a.status() != 201) { no.incrementAndGet(); continue; }
                        told.add(a.id()); pause(r.nextInt(40));
                        int version = Integer.parseInt(a.toString().replaceAll(".*버전 ", ""));
                        while (giveBack(port[0], "A", bike, version).status() == 0) { } backs.incrementAndGet();
                    } return null; }); }
                pause(600); sh("docker", "pause", st.lab.container); pause(1000); sh("docker", "unpause", st.lab.container);
            }
            var left = st.app(0).getBean(bike.outbox.Outbox.class); Box.waitFor(() -> left.left() == 0, "남은 알림을 모두 보내요");
            var ledger = new TreeSet<>(st.db.rows("SELECT approval_id FROM approval"));
            say("보낸 요청 %,d번, 답을 잃은 것 %,d번, 승인됐다는 답 %d건, 거절 %d건, 반납 %d번", sent.get(), lost.get(), told.size(), no.get(), backs.get());
            say("원장의 승인 %d건, 손님이 들은 번호와 %s", ledger.size(), ledger.equals(new TreeSet<>(told)) ? "모두 같음" : "다름");
            st.audit().forEach(l -> say("   %s", l));
            var redis = st.lab.cmd(); int behind = 0; for (int i = 1; i <= BIKES; i++) if (!("" + st.db.one("SELECT version_no FROM bike WHERE bike_id = ?", "B" + i)).equals(redis.get("lab05:{A:B" + i + "}:rev"))) behind++;
            say("Redis는 1초 동안 말이 없었어요. 지금 원본보다 뒤처진 자전거 %d대", behind);
            check(ledger, new TreeSet<>(told), "들은 답과 원장"); check(st.audit().stream().allMatch(l -> l.endsWith(": 0")), "모두 0"); check(0, behind, "캐시도 따라잡음");
        }
    }
    static Said send(Semaphore gate, int port, String me, String key, String bike, AtomicInteger sent) throws InterruptedException { gate.acquire(); try { sent.incrementAndGet(); return approve(port, "A", me, key, bike); } finally { gate.release(); } }
}
