import java.util.*;

public class Quiz {
    public static void main(String[] args) {
        Map<String, Integer> collapsed = new LinkedHashMap<>();          // 접힌 스택: "바깥;…;안쪽 표본수"
        collapsed.put("main;handle;parse", 3);
        collapsed.put("main;handle", 2);
        collapsed.put("main;report;parse", 5);
        collapsed.put("main;fib;fib;fib", 4);
        for (String f : List.of("main", "handle", "parse", "fib")) {
            int total = 0, self = 0;
            for (var e : collapsed.entrySet()) {
                List<String> frames = List.of(e.getKey().split(";"));
                if (frames.contains(f)) total += e.getValue();
                if (frames.get(frames.size() - 1).equals(f)) self += e.getValue();
            }
            System.out.println(f + " total=" + total + " self=" + self);
        }
    }
}
