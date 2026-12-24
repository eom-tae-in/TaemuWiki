package ch47;

import bike.map.*;
import ch44.City;

import static lab.Lab.*;

/** Redis를 빼는 연습. 1초에 화면 400개에서, Redis를 건너뛰는 비율을 조금씩 올려요. 서버는 한 대예요. */
public class TakeOut {
    public static void main(String[] args) throws Exception {
        try (var city = new City("rd47t", 10, MapView.GRID)) {
            for (int direct : new int[]{-1, 0, 10, 50, 100}) {
                var app = city.server("bike.map.direct=" + Math.max(0, direct)); var map = app.getBean(MapView.class); var db = app.getBean(Stations.class); var holes = new java.util.concurrent.atomic.AtomicInteger();
                WhereItBreaks.run(city, t -> map.counts("A", t), 400, null); db.asked().reset();                    // 몸풀기
                double[] took = WhereItBreaks.run(city, t -> { var got = map.counts("A", t); holes.addAndGet(t.size() - got.size()); return got; }, 400, null);
                if (direct >= 0) say("Redis를 건너뛰는 화면 %3d%%   p99 %5.1fms   빈칸 %d칸   원본 조회 1초에 %3.0f번", direct, WhereItBreaks.at(took, .99), holes.get(), db.asked().sum() / (double) WhereItBreaks.SECONDS);
            }
        }
    }
}
