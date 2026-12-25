package ch22;

import static kit.Kit.*;

import java.util.*;
import org.springframework.modulith.core.*;

/** Spring Modulith가 폴더를 어떻게 모듈로 읽는지, 무엇을 어김으로 보는지 적어요. */
public class Modules {
    public static void main(String[] args) {
        show("표시 없이 폴더만", "ch22.plain");
        show("이름 붙인 문과 허락 목록", "ch22.named");
        show("공통 모듈이 닫혀 있음", "ch22.closed");
        show("공통 모듈을 OPEN으로", "ch22.open");
    }
    static void show(String title, String root) {
        //#region read
        var modules = ApplicationModules.of(root);
        var wrong = modules.detectViolations().getMessages();
        //#endregion
        say("[%s]", title);
        for (var m : modules) for (var n : m.getNamedInterfaces()) {
            var types = n.asJavaClasses().map(c -> c.getSimpleName()).filter(s -> !s.equals("package-info")).sorted().toList();
            if (!types.isEmpty()) say("  %s %s %s", pad(m.getIdentifier(), 8), pad(n.isUnnamed() ? "문" : "문 :: " + n.getName(), 13), String.join(", ", types));
        }
        if (wrong.isEmpty()) say("  어김 없음");
        for (var x : wrong) for (var line : tidy(x, root)) say("  %s", line);
        say("");
    }
    static List<String> tidy(String message, String root) {
        var first = message.lines().filter(l -> !l.isBlank()).limit(3).map(l -> l.replace(root + ".", "").strip()).toList();
        var out = new ArrayList<String>();
        for (int i = 0; i < first.size(); i++) { var s = first.get(i); s = (i == 0 ? "어김: " : "      ") + s; while (s.length() > 74) { int cut = s.lastIndexOf(' ', 74); out.add(s.substring(0, cut)); s = "      " + s.substring(cut + 1); } out.add(s); }
        return out;
    }
}
