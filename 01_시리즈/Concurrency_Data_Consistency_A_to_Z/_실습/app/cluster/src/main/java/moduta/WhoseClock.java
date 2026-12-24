package moduta;

import static moduta.Db.*;

import java.time.*;

/** 임대가 끝났는지 각자의 시계로 재면? 한 서버의 시계만 3초 빠르게 주입해요. 컴퓨터의 시간은 바꾸지 않아요. */
class WhoseClock {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            Clock exact = Clock.systemUTC(), fast = Clock.offset(exact, Duration.ofSeconds(3));
            db.run("job.sql");
            say("서버 시계로 재면: A %s, 1초 뒤 시계가 3초 빠른 B %s", byApp(db, "A", exact), nap(() -> byApp(db, "B", fast)));
            db.run("job.sql"); var x = new Leases(db);
            say("DB 시계로 재면: A %s, 1초 뒤 B %s", x.take("A", 3).isPresent() ? "맡음" : "못 맡음", nap(() -> x.take("B", 3).isPresent() ? "맡음" : "못 맡음"));
        });
        long wall = System.currentTimeMillis(), tick = System.nanoTime(); Thread.sleep(300);
        System.out.printf("경과 시간은 nanoTime으로: %d밀리초쯤 (벽시계의 차이는 시각이 고쳐지면 음수도 돼요)%n", (System.nanoTime() - tick) / 100_000_000 * 100);
        must(System.currentTimeMillis() >= wall, "이번에는 시각이 고쳐지지 않았어요");
    }
    static String nap(java.util.function.Supplier<String> next) { try { Thread.sleep(1000); } catch (InterruptedException e) { throw new IllegalStateException(e); } return next.get(); }
    static String byApp(Db db, String owner, Clock clock) {
        var now = LocalDateTime.now(clock);
        return db.jdbc.sql("UPDATE job_lease SET owner_id = ?, fence_no = fence_no + 1, expires_at = ? WHERE job_id = 'J1' AND expires_at <= ?").params(owner, now.plusSeconds(3), now).update() == 1 ? "맡음" : "못 맡음";
    }
}
