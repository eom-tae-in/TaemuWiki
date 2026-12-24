package moduta;

import static moduta.Db.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 소식이 밀리고, 캐시가 옛 값으로 돌아가고, 자물쇠의 답이 사라진 하루. 실제 DB, Kafka, Redis와 가짜 자물쇠로 다시 만들어요. */
class BadDay {
    static final int BIKES = 20;
    final Db db; final Topic topic; final RedisLock x; final Relay relay; final Map<String, Outside> locks = new HashMap<>(); final Map<String, Unlocks> unlocks = new HashMap<>();      // 자전거마다 자물쇠 하나
    volatile boolean relayOn = true, open = true, askOriginal; final Semaphore seats = new Semaphore(3); final Map<String, AtomicInteger> said = new ConcurrentHashMap<>(); final AtomicInteger looks = new AtomicInteger(), wrongLooks = new AtomicInteger(), mostUnknown = new AtomicInteger(), rider = new AtomicInteger();
    final ScheduledExecutorService jobs = Executors.newScheduledThreadPool(3, r -> { var t = new Thread(r); t.setDaemon(true); return t; }); final Random random = new Random(11);

    BadDay(Db db) throws Exception {
        this.db = db; topic = Topic.fresh("bikes", 1); x = new RedisLock(); relay = new Relay(db, topic);
        db.run("schema.sql"); db.run("device.sql"); db.run("event.sql");
        for (int i = 1; i <= BIKES; i++) { String b = "N" + i; db.jdbc.sql("INSERT INTO bike VALUES ('A', ?, 'AVAILABLE', 7)").param(b).update(); cell(b).saveIfNewer(7, "AVAILABLE", 600); var lock = new Outside("열림", true, true); locks.put(b, lock); unlocks.put(b, unlocks(lock)); }
        jobs.scheduleWithFixedDelay(this::relayOnce, 0, 50, TimeUnit.MILLISECONDS); jobs.scheduleWithFixedDelay(this::checkLocks, 0, 300, TimeUnit.MILLISECONDS);
        Thread.startVirtualThread(this::follow);
    }
    Unlocks unlocks(Outside lock) {
        return new Unlocks(db, new Outside.Line(lock.url)) {
            // #region release
            /** 자전거가 풀린 것도 지도가 알아야 해요. 같은 트랜잭션에 소식을 적어요. */
            @Override int release(Job j, String why) {
                return db.tx.execute(s -> {
                    int rows = super.release(j, why);
                    if (rows == 1) tell(j.bike(), j.version() + 1, "AVAILABLE");
                    return rows;
                });
            }
            // #endregion
        };
    }
    BikeCache cell(String bike) { var c = new BikeCache(db, x); c.key = "map:" + topic.name + ":" + bike; return c; }
    void tell(String bike, int version, String state) { db.jdbc.sql("INSERT INTO outbox (event_id, tenant_id, ride_id, version_no, body) VALUES (?, 'A', ?, ?, ?)").params(bike + ":" + version, bike, version, bike + ":" + version + ":" + state).update(); }
    void relayOnce() { try { if (relayOn) relay.once(); } catch (RuntimeException e) { /* 다음에 다시 */ } }
    void follow() {
        try (var c = Topic.consumer("map-" + topic.name)) { c.subscribe(List.of(topic.name)); while (open) for (var r : c.poll(Duration.ofMillis(100))) { var p = r.value().split(":"); cell(p[0]).saveIfNewer(Integer.parseInt(p[1]), p[2], 600); c.commitSync(); } }
    }
    /** 보낸 지 0.3초가 지났는데 답을 모르는 자물쇠를 확인해요. */
    void checkLocks() {
        try { for (var j : jobs("SENT")) if (!lockTold.containsKey(j.command()) || System.nanoTime() - lockTold.get(j.command()) > 300_000_000L) unlocks.get(j.bike()).check(j); } catch (Exception e) { /* 다음에 다시 */ }
    }
    final Map<String, Long> lockTold = new ConcurrentHashMap<>();
    List<Unlocks.Job> jobs(String state) { return db.jdbc.sql("SELECT approval_id, command_id, bike_id, held_version, job_state, tries FROM unlock_job WHERE job_state = ?").param(state).query((r, i) -> new Unlocks.Job(r.getString(1), r.getString(2), r.getString(3), r.getInt(4), r.getString(5), r.getInt(6))).list(); }
    int unknown() { return db.jdbc.sql("SELECT COUNT(*) FROM unlock_job WHERE job_state = 'SENT'").query(Integer.class).single(); }
    void count(String what) { said.computeIfAbsent(what, k -> new AtomicInteger()).incrementAndGet(); }

    /** 손님 한 명: 지도에서 빈 자전거를 고르고, 빌리고, 잠깐 타고, 반납해요. */
    void customer() throws Exception {
        String me = "P" + rider.incrementAndGet(); var free = new ArrayList<String>(); int from = ThreadLocalRandom.current().nextInt(BIKES);
        for (int i = 0; i < BIKES; i++) { String b = "N" + (1 + (from + i) % BIKES), v = x.redis.get(cell(b).key); if (v != null && BikeCache.state(v).equals("AVAILABLE")) free.add(b); }
        if (free.isEmpty() && askOriginal) free.addAll(fromOriginal());
        if (free.isEmpty()) { count("빈 자전거 없음"); return; }
        String bike = free.get(0); looks.incrementAndGet();
        var now = new Now(true, 0, true, unknown());
        if (LightsKt.rent(now) instanceof Serve.Refuse) { count("거절: 자물쇠 점검 중"); return; }
        Unlocks.Job job;
        // #region rent
        try {
            job = hold(me, bike);                        // 승자는 원본 DB가 정해요
        } catch (IllegalStateException taken) {          // 지도가 틀렸네요
            var truth = original(bike);
            cell(bike).saveIfNewer(truth.version(), truth.state(), 600);
            count("거절: 방금 나갔어요");                  // 그 칸만 바로 고쳐요
            return;
        }
        // #endregion
        lockTold.put(job.command(), System.nanoTime()); unlocks.get(bike).send(job); mostUnknown.accumulateAndGet(unknown(), Math::max);
        String end = state(job); count(end.equals("SENT") ? "확인 중으로 답함" : "바로 열림");
        for (int i = 0; i < 200 && end.equals("SENT"); i++) { Thread.sleep(50); end = state(job); }
        if (!end.equals("OPENED")) { count("확인 끝: 안 열려서 되돌림"); return; }
        Thread.sleep(400 + ThreadLocalRandom.current().nextInt(800)); giveBack(job);
    }
    // #region ask
    /** 지도에 하나도 없을 때만, 정해 둔 자리 안에서 원본에 다섯 대를 물어요. */
    List<String> fromOriginal() {
        if (!seats.tryAcquire()) return List.of();       // 몰리면 묻지 않아요
        try {
            return db.jdbc.sql("""
                    SELECT bike_id FROM bike WHERE tenant_id = 'A'
                      AND bike_state = 'AVAILABLE' AND bike_id LIKE 'N%'
                    ORDER BY bike_id LIMIT 5
                    """).query(String.class).list();
        } finally { seats.release(); }
    }
    // #endregion
    record Truth(int version, String state) { }
    Truth original(String bike) { return db.jdbc.sql("SELECT version_no, bike_state FROM bike WHERE tenant_id = 'A' AND bike_id = ?").param(bike).query((r, i) -> new Truth(r.getInt(1), r.getString(2))).single(); }
    String state(Unlocks.Job j) { return db.jdbc.sql("SELECT job_state FROM unlock_job WHERE approval_id = ?").param(j.approval()).query(String.class).single(); }
    Unlocks.Job hold(String me, String bike) {
        return db.tx.execute(s -> {
            String id = unlocks.get(bike).approve(me, bike); int v = db.jdbc.sql("SELECT held_version FROM approval WHERE approval_id = ?").param(id).query(Integer.class).single(); tell(bike, v, "HELD");
            return new Unlocks.Job(id, "C-" + me, bike, v, "READY", 0);
        });
    }
    void giveBack(Unlocks.Job j) { db.tx.executeWithoutResult(s -> { if (db.jdbc.sql("UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = ? AND bike_state = 'HELD' AND version_no = ?").params(j.bike(), j.version()).update() == 1) tell(j.bike(), j.version() + 1, "AVAILABLE"); }); }

    /** seconds 동안 1초에 손님 12명. 0.1초마다 지도와 원본을 견줘요. */
    void run(String name, int seconds) throws Exception {
        said.clear(); looks.set(0); mostUnknown.set(0); int cells = 0, wrong = 0; var all = new ArrayList<Future<?>>();
        try (var people = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < seconds * 12; i++) { all.add(people.submit(() -> { customer(); return null; })); Thread.sleep(1000 / 12); if (i % 3 == 0) { wrong += wrongCells().size(); cells += BIKES; } }
            for (var f : all) f.get(30, TimeUnit.SECONDS);
        }
        say("%s: 지도의 칸 %d%%가 원본과 다름, 가장 오래 못 나간 소식 %d초", name, 100 * wrong / cells, oldest()); say("  손님 %d명: %s", seconds * 12, new TreeMap<>(said)); say("  답을 모르는 자물쇠 가장 많을 때 %d개, 두 번 승인된 확보 %d건", mostUnknown.get(), twice());
        must(twice() == 0, "두 번 승인");
    }
    int oldest() { return db.jdbc.sql("SELECT COALESCE(MIN(" + (db.name.equals("mysql") ? "TIMESTAMPDIFF(SECOND, created_at, CURRENT_TIMESTAMP(6))" : "EXTRACT(EPOCH FROM CURRENT_TIMESTAMP(6) - created_at)::int") + "), 0) FROM outbox WHERE sent_at IS NULL AND created_at = (SELECT MIN(created_at) FROM outbox WHERE sent_at IS NULL)").query(Integer.class).single(); }
    /** 같은 자전거의 같은 번호로 두 번 승인된 것. */
    int twice() {
        return db.jdbc.sql("SELECT COUNT(*) FROM (SELECT bike_id FROM approval GROUP BY bike_id, held_version HAVING COUNT(*) > 1) d").query(Integer.class).single();
    }
    int opened() { return locks.values().stream().mapToInt(k -> k.effects.size()).sum(); }
    List<String> wrongCells() {
        var truth = new HashMap<String, String>(); db.jdbc.sql("SELECT bike_id, version_no, bike_state FROM bike WHERE bike_id LIKE 'N%'").query(r -> { truth.put(r.getString(1), r.getInt(2) + ":" + r.getString(3)); });
        return truth.entrySet().stream().filter(e -> !e.getValue().equals(x.redis.get(cell(e.getKey()).key))).map(Map.Entry::getKey).toList();
    }
    public static void main(String[] args) throws Exception {
        LightsKt.main();
        Db.each(db -> {
            var d = new BadDay(db); Thread.sleep(3000); d.run("평소", 6);
            d.incident("셋이 겹침, 지도만 믿음", false); d.incident("셋이 겹침, 빈 자전거가 없으면 원본에 물음", true);
            d.run("복구한 뒤", 6); Thread.sleep(1500); check(d); d.open = false; Thread.sleep(300); d.jobs.shutdownNow(); d.locks.values().forEach(Outside::close); d.x.close();
        });
    }
    /** 릴레이가 멈추고, 캐시가 어제의 사본으로 돌아가고, 자물쇠의 답이 자꾸 사라져요. 10초 뒤에 고쳐요. */
    void incident(String name, boolean ask) throws Exception {
        askOriginal = ask; relayOn = false; for (int i = 1; i <= BIKES; i++) x.redis.set(cell("N" + i).key, "7:AVAILABLE");
        var flaky = jobs.scheduleWithFixedDelay(() -> locks.values().forEach(k -> k.net = random.nextInt(3) == 0 ? Outside.Net.OK : random.nextInt(2) == 0 ? Outside.Net.LOSE_REPLY : Outside.Net.LOSE_COMMAND), 0, 200, TimeUnit.MILLISECONDS);
        run(name, 10); flaky.cancel(false); locks.values().forEach(k -> k.net = Outside.Net.OK);
        int waiting = db.jdbc.sql("SELECT COUNT(*) FROM outbox WHERE sent_at IS NULL").query(Integer.class).single(), wrong = wrongCells().size(); long t = System.nanoTime(); relayOn = true;
        while (!wrongCells().isEmpty() || unknown() > 0) { Thread.sleep(50); must(System.nanoTime() - t < 30_000_000_000L, "안 풀림 " + wrongCells()); }
        say("  릴레이를 다시 켬: 밀린 소식 %d건, 틀린 칸 %d개, 모두 맞을 때까지 %.1f초", waiting, wrong, (System.nanoTime() - t) / 1e9);
    }
    /** 복구가 끝났다고 말하기 전에 건별로 봐요. */
    static void check(BadDay d) {
        var db = d.db; int opened = db.jdbc.sql("SELECT COUNT(*) FROM unlock_job WHERE job_state = 'OPENED'").query(Integer.class).single(), released = db.jdbc.sql("SELECT COUNT(*) FROM unlock_job WHERE job_state = 'RELEASED'").query(Integer.class).single(), other = db.count("unlock_job") - opened - released;
        say("검증: 승인 %d건 = 열림 %d + 되돌림 %d, 끝나지 않은 것 %d, 자물쇠가 실제로 열린 횟수 %d, 틀린 칸 %d개, 안 나간 소식 %d건", db.count("approval"), opened, released, other, d.opened(), d.wrongCells().size(), db.jdbc.sql("SELECT COUNT(*) FROM outbox WHERE sent_at IS NULL").query(Integer.class).single());
        must(other == 0 && opened == d.opened() && d.wrongCells().isEmpty(), "검증");
    }
}
