package ch20;

import static kit.Kit.*;

import com.tngtech.archunit.core.domain.*;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.*;

/** 기준 코드(lab09)의 세 모듈에서 자바가 연 것, 모듈이 연 것, 밖에서 실제로 쓰는 것을 세요. */
public class Doors {
    public static void main(String[] args) {
        var code = new ClassFileImporter().importPackages("ride");
        int[] w = {12, 10, 14, 14, 16};
        row(w, "모듈", "타입", "자바 public", "모듈의 문", "밖에서 쓰는 것");
        for (var m : List.of("rental", "rewards", "delivery")) {
            var all = top(code, m);
            row(w, m, all.size(), count(all, Doors::isPublic), count(all, c -> isDoor(c, m)), count(all, c -> !users(code, c).isEmpty()));
        }
        say("");
        int[] v = {18, 22, 20};
        row(v, "대여의 타입", "모듈의 문인가", "이름을 아는 다른 모듈");
        for (var c : top(code, "rental")) if (isPublic(c)) row(v, c.getSimpleName(), isDoor(c, "rental") ? "문" : "속 (public)", users(code, c).isEmpty() ? "없음" : String.join(", ", users(code, c)));
    }
    static boolean isPublic(JavaClass c) { return c.getModifiers().contains(JavaModifier.PUBLIC); }
    /** 모듈의 루트 패키지에 있는 public 타입이 문이에요. */
    static boolean isDoor(JavaClass c, String m) { return isPublic(c) && c.getPackageName().equals("ride." + m); }
    static List<JavaClass> top(JavaClasses cs, String m) { return cs.stream().filter(c -> c.isTopLevelClass() && c.getPackageName().startsWith("ride." + m)).sorted(Comparator.comparing((JavaClass c) -> !isDoor(c, m)).thenComparing(JavaClass::getSimpleName)).toList(); }
    static long count(List<JavaClass> cs, java.util.function.Predicate<JavaClass> p) { return cs.stream().filter(p).count(); }
    static String module(JavaClass c) { var p = c.getPackageName().split("\\."); return p.length > 1 ? p[1] : "ride"; }
    static TreeSet<String> users(JavaClasses cs, JavaClass t) { var out = new TreeSet<String>(); for (var d : t.getDirectDependenciesToSelf()) if (!module(d.getOriginClass()).equals(module(t))) out.add(module(d.getOriginClass())); return out; }
}
