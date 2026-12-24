package ch44;

import bike.map.*;

import java.util.*;

import static lab.Lab.*;

/** 앱 서버를 늘리면 원본도 더 바빠질까요? 서버 안 캐시만 있을 때와, 사이에 Redis가 있을 때예요. 시계는 계산으로 돌려요. */
public class EightServers {
    static final int PER_SECOND = 200, SECONDS = 60;

    // #region ask
    /** L1만. 서버마다 저마다 3초씩 들고 있어요. */
    static boolean nearOnly(Map<String, Long>[] l1, int server, String tile, long now) {
        Long at = l1[server].get(tile);
        if (at != null && now - at <= 3_000) return false;
        l1[server].put(tile, now);
        return true;                                              // 원본에 다녀왔어요
    }
    // #endregion

    @SuppressWarnings("unchecked")
    public static void main(String[] args) {
        var town = new bike.sample.Town(44); var grid = MapView.GRID;
        say("              %s Redis와 함께", pad("서버 안 캐시만", 33));
        for (int servers : new int[]{1, 2, 4, 8, 16}) {
            var r = new Random(44); Map<String, Long>[] l1 = new Map[servers]; for (int i = 0; i < servers; i++) l1[i] = new HashMap<>();
            var shared = new HashMap<String, Long>(); long near = 0, with = 0, held = 0;
            for (int v = 0; v < PER_SECOND * SECONDS; v++) {
                int i = r.nextInt(bike.sample.Town.STATIONS), who = r.nextInt(servers); long now = v * 1000L / PER_SECOND;
                double lat = town.lat[i] + (r.nextDouble() - 0.5) * 0.02, lon = town.lon[i] + (r.nextDouble() - 0.5) * 0.02;
                boolean a = false, b = false;
                for (String t : City.tiles(grid, new City.Screen(lat - City.TALL / 2, lon - City.WIDE / 2, lat + City.TALL / 2, lon + City.WIDE / 2))) {
                    a |= nearOnly(l1, who, t, now);
                    Long at = shared.get(t); if (at == null || now - at > 3_000) { shared.put(t, now); b = true; }
                }
                if (a) near++; if (b) with++;
            }
            for (var m : l1) held += m.size();
            say("앱 서버 %2d대  원본 1초 %5.1f번, 조각 %,5d개    원본 1초 %4.1f번, 조각 %d개", servers, near / (double) SECONDS, held, with / (double) SECONDS, shared.size());
        }
    }
}
