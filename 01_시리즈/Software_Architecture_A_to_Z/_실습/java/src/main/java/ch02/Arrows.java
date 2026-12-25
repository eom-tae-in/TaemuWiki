package ch02;

import static kit.Kit.*;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.library.metrics.ArchitectureMetrics;
import com.tngtech.archunit.library.metrics.MetricsComponents;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** 기준 코드의 모듈 셋이 서로를 얼마나 아는지 컴파일된 클래스에서 세요. */
public class Arrows {
    public static void main(String[] args) {
        //#region metrics
        var code = new ClassFileImporter().importPackages("ride.rental..", "ride.rewards..", "ride.delivery..");
        var parts = MetricsComponents.fromPackages(Set.of(
                code.getPackage("ride.rental"), code.getPackage("ride.rewards"), code.getPackage("ride.delivery")));
        var m = ArchitectureMetrics.componentDependencyMetrics(parts);
        //#endregion
        int[] w = {16, 18, 18};
        row(w, "모듈", "내가 아는 모듈", "나를 아는 모듈", "불안정도 I");
        for (String p : new String[]{"rental", "rewards", "delivery"}) {
            String id = "ride." + p;
            row(w, p, m.getEfferentCoupling(id), m.getAfferentCoupling(id), "%.2f".formatted(m.getInstability(id)));
        }
        var seen = new TreeMap<String, TreeSet<String>>();
        for (var c : code) for (var d : c.getDirectDependenciesFromSelf()) {
            String from = module(c.getPackageName()), to = module(d.getTargetClass().getPackageName());
            if (to != null && from != null && !from.equals(to)) seen.computeIfAbsent(from + " → " + to, k -> new TreeSet<>()).add(d.getTargetClass().getBaseComponentType().getName().replaceFirst("ride\\.\\w+\\.", "").replaceFirst("\\$.*", ""));
        }
        seen.forEach((k, v) -> say("%s 아는 이름: %s", pad(k, 20), String.join(", ", v)));
    }

    static String module(String pkg) { return pkg.startsWith("ride.") ? pkg.split("\\.")[1] : null; }
}
