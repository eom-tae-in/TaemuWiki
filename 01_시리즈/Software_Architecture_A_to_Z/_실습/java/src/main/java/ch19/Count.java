package ch19;

import static kit.Kit.*;

import com.tngtech.archunit.core.domain.*;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.*;

/** 같은 기능 셋(반납, 이용 내역, 지도)을 세 방식으로 놓고, 바꿀 때 열어 볼 파일과 폴더, 밖에 열린 문을 세요. */
public class Count {
    public static void main(String[] args) {
        int[] w = {26, 20, 20};
        row(w, "세어 본 것", "계층별", "기능별", "수직 슬라이스");
        var cs = new LinkedHashMap<String, JavaClasses>(); for (var l : List.of("layer", "feature", "slice")) cs.put(l, new ClassFileImporter().importPackages("ch19." + l));
        line(w, "파일(클래스)", cs, c -> top(c).size() + "개");
        line(w, "목록에 칸 하나 더하기", cs, c -> reach(c, "RideListController", "ListRides"));
        line(w, "반납 규칙 바꾸기", cs, c -> reach(c, "ReturnController", "ReturnBike"));
        line(w, "폴더 사이의 의존선", cs, c -> { var s = new TreeSet<String>(); for (var x : c) for (var d : x.getDirectDependenciesFromSelf()) if (d.getTargetClass().getPackageName().startsWith("ch19") && !d.getTargetClass().getPackageName().equals(x.getPackageName())) s.add(x.getPackageName() + d.getTargetClass().getPackageName()); return s.size() + "개"; });
        line(w, "폴더 밖에서 쓸 수 있는 것", cs, c -> top(c).stream().filter(x -> x.getModifiers().contains(JavaModifier.PUBLIC)).count() + "개");
    }
    static void line(int[] w, String name, Map<String, JavaClasses> cs, java.util.function.Function<JavaClasses, String> f) { var out = new ArrayList<Object>(List.of(name)); cs.values().forEach(c -> out.add(f.apply(c))); row(w, out.toArray()); }
    static List<JavaClass> top(JavaClasses cs) { return cs.stream().filter(JavaClass::isTopLevelClass).toList(); }
    /** 입구에서 따라가며 만나는 파일과 폴더. */
    static String reach(JavaClasses cs, String... starts) {
        var todo = new ArrayDeque<JavaClass>(); var seen = new TreeSet<String>(); var dirs = new TreeSet<String>();
        for (var c : top(cs)) if (List.of(starts).contains(c.getSimpleName())) todo.add(c);
        while (!todo.isEmpty()) { var c = todo.poll(); if (!seen.add(c.getName())) continue; dirs.add(c.getPackageName()); for (var d : c.getDirectDependenciesFromSelf()) { var t = d.getTargetClass(); if (t.getPackageName().startsWith("ch19") && t.isTopLevelClass()) todo.add(t); } }
        return "파일 " + seen.size() + ", 폴더 " + dirs.size();
    }
}
