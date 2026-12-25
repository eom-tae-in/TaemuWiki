package ch04;

import static kit.Kit.*;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.HashSet;
import java.util.Set;

/** 부탁마다 고칠 클래스를 지나는 시험이 몇 개인지 컴파일된 코드에서 세요. */
public class Requests {
    public static void main(String[] args) throws Exception {
        var code = new ClassFileImporter().importPackages("ch04");
        int passed = 0;
        for (var c : code) if (c.isAssignableTo(Checks.Check.class) && !c.isInterface()) { var k = Class.forName(c.getName()).getDeclaredConstructor(); k.setAccessible(true); ((Runnable) k.newInstance()).run(); passed++; }
        say("시험 %d개 통과(한 클래스 8, 나눈 판 8)", passed);
        int[] w = {26, 14, 16, 22};
        row(w, "부탁", "부탁한 사람", "한 클래스", "셋으로 나눈 판");
        Object[][] asks = {{"대여소 확인 강화", "대여 운영", "ReturnRule"}, {"300점을 350점으로", "보상", "ReturnPoints"}, {"안내 문구 바꾸기", "마케팅", "ReturnNotice"}};
        for (var a : asks) row(w, a[0], a[1], "시험 " + reach(code, "ch04.one.ReturnDesk", "One_") + "개", "시험 " + reach(code, "ch04.split." + a[2], "Split_") + "개 (" + a[2] + ")");
    }

    static long reach(Iterable<JavaClass> code, String changed, String prefix) {
        long n = 0;
        for (var c : code) if (c.getSimpleName().startsWith(prefix) && closure(c, new HashSet<>()).contains(changed)) n++;
        return n;
    }

    static Set<String> closure(JavaClass c, Set<String> seen) {
        if (!c.getPackageName().startsWith("ch04") || c.getName().equals("ch04.Checks") || !seen.add(c.getName())) return seen;
        for (var d : c.getDirectDependenciesFromSelf()) {
            var t = d.getTargetClass();
            if (t.getName().equals("ch04.Checks") && c.getSimpleName().startsWith("One_") && d.getDescription().contains("desk(")) seen.add("ch04.one.ReturnDesk");
            closure(t, seen);
        }
        return seen;
    }
}
