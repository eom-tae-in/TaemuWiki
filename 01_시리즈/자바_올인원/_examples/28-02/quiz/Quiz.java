import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Quiz {
    static final class Id {
        final String v;
        Id(String v) { this.v = v; }
        @Override public boolean equals(Object o) { return o instanceof Id i && i.v.equals(v); }
    }

    public static void main(String[] args) {
        Set<Id> ids = new HashSet<>(List.of(new Id("a")));
        Map<Set<String>, Integer> m = new HashMap<>();
        Set<String> key = new HashSet<>(Set.of("x"));
        m.put(key, 1);
        key.add("y");
        System.out.println(ids.contains(new Id("a")) + " " + m.get(key) + " " + m.get(Set.of("x")));

        BigDecimal a = new BigDecimal("1.10"), b = new BigDecimal("1.1");
        System.out.println(a.equals(b) + " " + a.compareTo(b) + " " + a.stripTrailingZeros() + " " + BigDecimal.valueOf(1.10));

        Integer i = 1000, j = 1000;
        Long c = 127L, d = 127L;
        System.out.println((i == j) + " " + (c == d) + " " + i.equals(1000) + " " + Long.valueOf(1).equals(1));

        List<String> src = new ArrayList<>(List.of("a"));
        List<String> view = Collections.unmodifiableList(src);
        List<String> copy = List.copyOf(src);
        src.add("b");
        String[] arr = {"p", "q"};
        List<String> asList = Arrays.asList(arr);
        arr[0] = "z";
        System.out.println(view.size() + " " + copy.size() + " " + asList.get(0));
    }
}
