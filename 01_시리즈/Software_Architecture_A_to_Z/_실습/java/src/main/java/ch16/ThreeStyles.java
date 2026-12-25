package ch16;

import static kit.Kit.*;

import ch16.domain.Ride;
import ch16.layered.RideService;
import ch16.script.Scripts;
import java.sql.Connection;

/** 같은 요금 규칙을 세 가지 방법으로. 정기권 규칙이 새로 생긴 뒤 예상 요금과 진짜 요금을 견줘요. */
public class ThreeStyles {
    public static void main(String[] args) throws Exception {
        try (var db = h2("ch16")) {
            sql(db, "CREATE TABLE ride(id VARCHAR(9) PRIMARY KEY, pass VARCHAR(9), fee INT)", "INSERT INTO ride VALUES('R1','NONE',NULL),('R2','YEAR',NULL)");
            int[] w = {26, 20, 20};
            row(w, "예상 → 진짜 요금", "보통 45분", "정기권 45분");
            row(w, "트랜잭션 스크립트", pair(Scripts.preview(db, "R1", 45), Scripts.close(db, "R1", 45)), pair(Scripts.preview(db, "R2", 45), Scripts.close(db, "R2", 45)));
            var service = new RideService(new DbRides(db));
            row(w, "서비스 계층", pair(service.preview("R1", 45), service.close("R1", 45)), pair(service.preview("R2", 45), service.close("R2", 45)));
            var a = new Ride(Ride.Pass.NONE); var b = new Ride(Ride.Pass.YEAR); int pa = a.feeFor(45), pb = b.feeFor(45); a.close(45); b.close(45);
            row(w, "도메인 모델", pair(pa, a.fee()), pair(pb, b.fee()));
        }
    }
    static String pair(int preview, int real) { return preview + " → " + real + (preview == real ? "" : " 다름"); }

    record DbRides(Connection db) implements RideService.Rides {
        public RideService.Ride find(String id) { var r = new RideService.Ride(); r.id = id; r.pass = one(db, "SELECT pass FROM ride WHERE id=?", id); return r; }
        public void save(RideService.Ride r) { write(db, "UPDATE ride SET fee=? WHERE id=?", r.fee, r.id); }
    }
}
