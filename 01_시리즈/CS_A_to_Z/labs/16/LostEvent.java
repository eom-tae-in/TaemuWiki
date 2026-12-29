import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** 로컬 캐시를 "지워라" 알림으로만 관리하다가 앱 3의 구독이 2초 끊겨요. 그 사이의 알림은 어떻게 될까요? */
public class LostEvent {
    record Entry(String cell, long until) {}

    /** 앱 인스턴스 하나: 로컬 캐시와 Redis 구독 */
    static final class App {
        final int id; final long ttlMs; final Map<Integer, Entry> memory = new ConcurrentHashMap<>();
        volatile Kit.Redis sub; int heard;
        App(int id, long ttlMs) throws Exception { this.id = id; this.ttlMs = ttlMs; subscribe(); }
        // region subscribe
        void subscribe() throws Exception {
            Kit.Redis r = sub = new Kit.Redis(); r.call("SUBSCRIBE", "area-changed");
            Thread.startVirtualThread(() -> {
                try { while (true) { List<?> m = (List<?>) r.read(); heard++; memory.remove(Integer.parseInt((String) m.get(2))); } }
                catch (Exception e) { /* 연결이 끊겼어요. 다시 구독해도 그동안의 알림은 오지 않아요 */ }
            });
        }
        String read(Connection db, int area) throws SQLException {
            Entry e = memory.get(area); long now = System.currentTimeMillis();
            if (e != null && now < e.until) return e.cell;
            String cell = Kit.readArea(db, area); memory.put(area, new Entry(cell, now + ttlMs)); return cell;
        }
        // endregion
    }

    /** 승인: 캐시를 보지 않고 원본의 조건부 갱신으로 정해요 */
    // region approve
    static String approve(Connection db, int area, String bike) throws SQLException {
        try (PreparedStatement q = db.prepareStatement("update map_bike set status = 'HELD' where area = ? and bike_id = ? and status = 'AVAILABLE'")) {
            q.setInt(1, area); q.setString(2, bike);
            return q.executeUpdate() == 1 ? "201" : "409 BIKE_UNAVAILABLE";
        }
    }
    // endregion

    static void run(String name, long ttlMs, boolean clearOnReconnect) throws Exception {
        Kit.prepare(); int area = 5;
        try (Connection db = Kit.db(); Kit.Redis pub = new Kit.Redis()) {
            db.createStatement().executeUpdate("update map_bike set status = 'HELD' where area = 5 and bike_id <> 'B17'");      // B17 한 대만 남겨요
            List<App> apps = new ArrayList<>(); for (int i = 0; i < 4; i++) apps.add(new App(i, ttlMs));
            for (App a : apps) a.read(db, area);
            System.out.println("[" + name + "]"); System.out.println("  처음            " + see(apps, db, area));

            apps.get(3).sub.close(); Thread.sleep(200);                                               // 앱 3의 구독이 끊겨요
            System.out.print("  B17 승인        " + approve(db, area, "B17"));
            db.createStatement().executeUpdate("update map_area set version = version + 1 where area = 5");
            System.out.println(", 알림을 받은 앱 " + pub.call("PUBLISH", "area-changed", "" + area) + "개");
            long t = System.currentTimeMillis(); Thread.sleep(300);
            System.out.println("  0.3초 뒤        " + see(apps, db, area));
            Thread.sleep(1500); if (clearOnReconnect) apps.get(3).memory.clear(); apps.get(3).subscribe();
            Thread.sleep(200); System.out.println("  다시 구독한 뒤  " + see(apps, db, area));
            System.out.println("  앱 3의 지도를 믿고 B17을 누르면 → " + approve(db, area, "B17"));
            long until = System.currentTimeMillis() + 3500; String fixed = "5초가 지나도 그대로";
            while (System.currentTimeMillis() < until) { if (apps.get(3).read(db, area).startsWith("0")) { fixed = "%.1f초 안에 맞음".formatted((System.currentTimeMillis() - t) / 1000.0); break; } Thread.sleep(50); }
            System.out.println("  앱 3의 지도가 맞기까지: " + fixed);
            for (App a : apps) a.sub.close();
        }
    }
    static String see(List<App> apps, Connection db, int area) throws SQLException {
        StringBuilder b = new StringBuilder(); for (App a : apps) b.append("앱").append(a.id).append(" ").append(a.read(db, area).split(":")[0]).append("대  "); return b.toString().strip();
    }

    public static void main(String[] args) throws Exception {
        long never = 1_000_000_000L;
        run("알림만 믿을 때", never, false); run("알림 + TTL 3초", 3000, false); run("알림 + 다시 구독하면 캐시 비우기", never, true);
    }
}
