package ch18;

import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static kit.Kit.*;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.TreeSet;

/** 고리 규칙(소스 의존은 안쪽으로만)을 두 판에 물어보고, 실행할 때 부른 차례와 견줘요. */
public class Rings {
    //#region rule
    static ArchRule onion(String root) {
        return onionArchitecture()
                .domainModels(root + ".domain..")
                .applicationServices(root + ".usecase..")
                .adapter("web", root + ".web..")
                .adapter("db", root + ".db..")
                .withOptionalLayers(true);
    }
    //#endregion

    public static void main(String[] args) {
        for (var v : new String[]{"good", "bad"}) {
            var classes = new ClassFileImporter().importPackages("ch18." + v);
            say("[%s]", v.equals("good") ? "안쪽으로만 아는 판" : "HTTP를 아는 판"); say("  소스에서 아는 방향: %s", String.join(", ", known(classes)));
            var r = onion("ch18." + v).evaluate(classes);
            say("  고리 규칙: %s", r.hasViolation() ? "어김 " + r.getFailureReport().getDetails().size() + "건" : "지킴");
            r.getFailureReport().getDetails().stream().map(d -> d.replaceAll("ch18\\.bad\\.\\w+\\.", "").replaceAll(" in \\(.*", "").replaceAll("<|>", "")).map(d -> d.length() > 72 ? d.substring(0, 69) + "..." : d).distinct().sorted().limit(3).forEach(d -> say("    " + d));
            say("  유스케이스가 아는 바깥 라이브러리: %s", outside(classes));
        }
    }
    static TreeSet<String> known(JavaClasses cs) { var out = new TreeSet<String>(); for (var c : cs) for (var d : c.getDirectDependenciesFromSelf()) { var t = d.getTargetClass(); if (t.getPackageName().startsWith("ch18.") && !t.getPackageName().equals(c.getPackageName())) out.add(last(c.getPackageName()) + " → " + last(t.getPackageName())); } return out; }
    static TreeSet<String> outside(JavaClasses cs) { var out = new TreeSet<String>(); for (var c : cs) if (c.getPackageName().endsWith("usecase")) for (var d : c.getDirectDependenciesFromSelf()) { var p = d.getTargetClass().getPackageName(); if (!p.startsWith("java") && !p.startsWith("ch18") && !p.isEmpty()) out.add(p); } return out; }
    static String last(String p) { return p.substring(p.lastIndexOf('.') + 1); }
}
