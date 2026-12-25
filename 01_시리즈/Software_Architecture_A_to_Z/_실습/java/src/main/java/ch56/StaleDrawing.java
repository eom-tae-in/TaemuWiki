package ch56;

import static kit.Kit.*;

import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.modulith.core.ApplicationModules;

/** 손으로 그린 모듈 그림(Mermaid)의 화살표를 코드의 의존과 견줘요. */
public class StaleDrawing {
    //#region arrow
    static final Pattern ARROW = Pattern.compile(
            "^\\s*(\\w+)(?:\\[[^\\]]*\\])?\\s*-->(\\|[^|]+\\|)?\\s*(\\w+)");

    static Set<String> drawn(Path file) throws Exception {
        var arrows = new TreeSet<String>();
        for (var line : Files.readAllLines(file)) {
            var m = ARROW.matcher(line);
            if (m.find()) arrows.add(m.group(1) + " → " + m.group(3));
        }
        return arrows;
    }
    //#endregion
    //#region code
    static Set<String> inCode() {
        var arrows = new TreeSet<String>();
        var all = ApplicationModules.of("ride");
        for (var from : all)
            from.getDirectDependencies(all).stream().forEach(d ->
                    arrows.add(from.getIdentifier() + " → "
                            + d.getTargetModule().getIdentifier()));
        return arrows;
    }
    //#endregion
    static int compare(String name) throws Exception {
        Set<String> picture = drawn(Path.of("drawings", name)), code = inCode();
        say("[%s]", name);
        int wrong = 0;
        for (var a : picture) if (!code.contains(a)) {
            var p = a.split(" → "); wrong++;
            say("  그림에만 있음  %s %s", pad(a, 20), code.contains(p[1] + " → " + p[0]) ? "코드는 반대 방향" : "코드에 이런 의존이 없음");
        }
        for (var a : code) if (!picture.contains(a)) { wrong++; say("  코드에만 있음  %s", a); }
        say("  맞는 화살표 %d개, 다른 것 %d개", picture.stream().filter(code::contains).count(), wrong);
        return wrong;
    }
    public static void main(String[] args) throws Exception {
        for (var name : List.of("from-memory.mmd", "pretty.mmd", "checked.mmd")) compare(name);
    }
}
