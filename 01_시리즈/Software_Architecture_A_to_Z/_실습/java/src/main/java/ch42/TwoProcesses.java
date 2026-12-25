package ch42;

import static kit.Kit.*;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import kit.Proc;
import kit.Ride;
import remote.RentalSide;
import remote.RewardServer;

/** 메서드로 부르던 보상을 다른 프로세스로 옮기면 무엇이 달라지나요? 보상이 세 번째에서 프로세스째 죽어요. PostgreSQL. */
public class TwoProcesses {
    /** 보상의 클래스가 대여의 클래스를 몇 개나 쓰는지 세요. */
    static long uses(String rewards, String rental) {
        return new ClassFileImporter().importPackages(rewards.substring(0, rewards.lastIndexOf('.'))).stream().filter(c -> c.getName().startsWith(rewards))
                .flatMap(c -> c.getDirectDependenciesFromSelf().stream()).map(d -> d.getTargetClass().getName()).filter(n -> n.startsWith(rental)).distinct().count();
    }
    /** 한 프로그램 판. 보상 코드가 죽으면 대여도 같이 죽어요. */
    public static class Together { public static void main(String[] a) throws Exception { try (var db = pg()) { for (int i = 1; i <= 5; i++) { RentalSide.close(db, "A", "R" + i, "E" + i, "U1", Ride.BEFORE); if (i == 3) Runtime.getRuntime().halt(137); } } } }

    public static void main(String[] args) throws Exception {
        int[] w = {36, 20}; row(w, "무엇이", "한 프로그램", "프로그램 둘");
        row(w, "보상이 쓰는 대여의 클래스", uses("ride.rewards", "ride.rental") + "개", uses("remote.RewardServer", "remote.RentalSide") + "개");
        row(w, "부르는 길", "메서드", "HTTP. 답이 없을 수 있음");
        String together, apart;
        try (var db = pg()) { RentalSide.tables(db); RewardServer.tables(db); Proc.lines(Together.class); together = one(db, "SELECT count(*) FROM rides.rental"); RentalSide.tables(db); }
        try (var db = pg(); var rewards = new Proc(RewardServer.class)) {
            for (int i = 1; i <= 5; i++) { RentalSide.close(db, "A", "R" + i, "E" + i, "U1", Ride.BEFORE); if (i == 3) rewards.kill(); }
            apart = one(db, "SELECT count(*) FROM rides.rental");
        }
        row(w, "보상이 죽은 뒤까지 끝난 반납", "5건 중 " + together + "건", "5건 중 " + apart + "건");
        try (var db = pg()) {
            sql(db, "DROP SCHEMA rides CASCADE", "DROP SCHEMA benefits CASCADE");
        }
    }
}
