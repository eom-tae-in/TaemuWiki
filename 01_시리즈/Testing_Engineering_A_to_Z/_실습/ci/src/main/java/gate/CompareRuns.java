package gate;

import java.nio.file.Path;
import java.util.*;

/** 연습문제 38. 두 번의 실행에서 돈 테스트의 수와 이름을 견줘요. */
public class CompareRuns {
    public static void main(String[] args) throws Exception {
        var before = names(args[0]); var after = names(args[1]);
        System.out.println("건수: 어제 " + before.size() + ", 오늘 " + after.size());
        var gone = new TreeSet<>(before); gone.removeAll(after);
        var fresh = new TreeSet<>(after); fresh.removeAll(before);
        System.out.println("사라진 것: " + gone + "\n새로 생긴 것: " + fresh);
        Results.required(List.of("P01", "P02", "P03"), Results.read(List.of(Path.of(args[1])), null)).forEach((id, c) -> System.out.println("필수 " + id + ": " + c.outcome().name().replace('_', ' ')));
    }
    static Set<String> names(String folder) throws Exception {
        var names = new TreeSet<String>();
        for (var c : Results.read(List.of(Path.of(folder)), null)) names.add(c.name().replace("()", ""));
        return names;
    }
}
