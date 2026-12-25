package ch48;

import static kit.Kit.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** SQL 글자에서 표 이름을 찾아, 그 표의 주인이 아닌 모듈이 쓰는 곳을 알려요. */
public class TableOwners {
    //#region scan
    static final Pattern TABLE = Pattern.compile(
            "(?i)\\b(?:FROM|INTO|UPDATE|JOIN)\\s+([a-z_]+)");

    /** 표의 주인은 저마다의 만들기 대본(CREATE TABLE)에서 읽어요. */
    static List<String> strangers(Path src, Map<String, String> owner)
            throws IOException {
        var found = new ArrayList<String>();
        try (var files = Files.walk(src)) {
            for (var f : files.filter(Files::isRegularFile).toList()) {
                String module = src.relativize(f).getName(0).toString();
                var m = TABLE.matcher(Files.readString(f));
                while (m.find()) {
                    String who = owner.get(m.group(1).toLowerCase());
                    if (who != null && !who.equals(module))
                        found.add(module + " → " + who + "의 " + m.group(1));
                }
            }
        }
        return found;
    }
    //#endregion
    static Map<String, String> owners(Path resources) throws IOException {
        var owner = new TreeMap<String, String>();
        for (String module : List.of("rental", "rewards")) { var m = Pattern.compile("(?i)CREATE TABLE ([a-z_]+)").matcher(Files.readString(resources.resolve(module + ".sql"))); while (m.find()) owner.put(m.group(1), module); }
        return owner;
    }
    public static void main(String[] args) throws Exception {
        var owner = owners(Path.of("lab09/src/main/resources")); say("표의 주인: %s", owner);
        say("앱 코드에서 남의 표를 쓰는 곳: %d곳", strangers(Path.of("lab09/src/main/java/ride"), owner).size());
        var test = strangers(Path.of("lab09/src/test/java"), owner); say("시험 코드에서 표를 직접 만지는 곳: %d곳", test.size());
    }
}
