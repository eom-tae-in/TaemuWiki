package ch10;

import static kit.Kit.*;

import ch10.one.Bike;
import ch10.one.Contexts.*;
import com.tngtech.archunit.core.domain.JavaFieldAccess.AccessType;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.TreeMap;
import java.util.TreeSet;

/** 한 Bike의 칸을 누가 고치는지 컴파일된 코드에서 읽고, 상태 칸 하나를 셋이 고칠 때 무슨 일이 나는지 봐요. */
public class OneBike {
    public static void main(String[] args) {
        var writers = new TreeMap<String, TreeSet<String>>();
        for (var c : new ClassFileImporter().importPackages("ch10.one")) for (var a : c.getFieldAccessesFromSelf())
            if (a.getTargetOwner().getSimpleName().equals("Bike") && !c.getSimpleName().equals("Bike") && a.getAccessType() == AccessType.SET)
                writers.computeIfAbsent(a.getTarget().getName(), k -> new TreeSet<>()).add(c.getSimpleName());
        say("Bike의 칸 %d개", Bike.class.getFields().length);
        say("고치는 곳이 둘 이상인 칸: %s", writers.entrySet().stream().filter(e -> e.getValue().size() > 1).map(e -> e.getKey() + " " + e.getValue()).toList());
        say("고치는 곳이 하나인 칸");
        var one = new TreeMap<String, TreeSet<String>>();
        writers.forEach((field, who) -> { if (who.size() == 1) one.computeIfAbsent(who.first(), k -> new TreeSet<>()).add(field); });
        one.forEach((who, fields) -> row(new int[]{10}, "  " + who, String.join(", ", fields)));

        var bike = new Bike(); bike.tenant = "A"; bike.number = "B17"; bike.status = "AVAILABLE";
        //#region story
        var rental = new Rental(); var repair = new Repair();
        repair.take(bike, "벨 고장");                  // 08:00 정비 기사가 접수
        rental.close(bike, "S1");                      // 08:01 늦게 온 어제의 반납 신호
        boolean u1 = rental.open(bike, "U1");          // 08:02 이용자가 빌림
        repair.finish(bike);                           // 08:03 정비 기사가 "끝" 누름
        boolean u2 = rental.open(bike, "U2");          // 08:04 다른 이용자도 빌림
        //#endregion
        say("상태 칸 하나를 함께 고치면: U1 대여 %s, U2 대여 %s, 지금 타는 사람 기록 %s", u1, u2, bike.renter);

        //#region split
        record Lending(String renter) { }              // 대여만 고쳐요
        record Fitness(boolean rideable) { }           // 정비만 고쳐요
        var fit = new Fitness(false); var lend = new Lending(null);
        boolean first = fit.rideable() && lend.renter() == null;     // U1: 정비 중이라 거절
        fit = new Fitness(true);
        boolean second = fit.rideable() && lend.renter() == null;    // U2: 이제 돼요
        //#endregion
        say("저마다 자기 상태를 가지면: U1 대여 %s, U2 대여 %s", first, second);
    }
}
