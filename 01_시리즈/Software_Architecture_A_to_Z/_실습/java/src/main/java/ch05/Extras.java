package ch05;

import static kit.Kit.*;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.TreeSet;

/** 쓰지 않는 확장 지점과 너무 넓은 인터페이스의 값을 세요. */
public class Extras {
    /** 전달기에게 필요한 것은 둘뿐인데 대여의 모든 일이 들어 있어요. */
    interface RentalService { void open(); void close(); void extend(); void cancel(); void report(); void find(); void acknowledge(); void listByRider(); void fixTime(); }

    public static void main(String[] args) {
        var code = new ClassFileImporter().importPackages("ch04.split", "ch05.plugin");
        say("\"300점은 어디서 정하나요?\"에 답하려고 열어 볼 파일");
        say("  ReturnPoints        %d개", trail(code.get("ch04.split.ReturnPoints"), new TreeSet<>()).size());
        var t = trail(code.get("ch05.plugin.PluginPoints"), new TreeSet<>());
        say("  확장 지점을 둔 판   %d개", t.size());
        say("시험용 가짜에 적어야 할 메서드");
        say("  넓은 인터페이스     %d개", RentalService.class.getDeclaredMethods().length);
        say("  PendingReturns      %d개", ride.rental.PendingReturns.class.getDeclaredMethods().length);
    }

    static TreeSet<String> trail(JavaClass c, TreeSet<String> seen) {
        if (!c.getPackageName().startsWith("ch0") || !seen.add(c.getSimpleName())) return seen;
        for (var d : c.getDirectDependenciesFromSelf()) trail(d.getTargetClass(), seen);
        return seen;
    }
}
