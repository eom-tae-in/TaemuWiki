import java.util.*;

public class Quiz {
    static final class Key {
        final String id;
        Key(String id) { this.id = id; }
    }

    record RKey(String id) {}

    static final class Box {
        int v;
        Box(int v) { this.v = v; }
        @Override public boolean equals(Object o) { return o instanceof Box b && b.v == v; }
        @Override public int hashCode() { return v; }
    }

    public static void main(String[] args) {
        Map<Object, Integer> cache = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            cache.put(new Key("x"), i);
            cache.put(new RKey("x"), i);
        }

        Set<Box> set = new HashSet<>();
        Box b = new Box(1);
        set.add(b);
        b.v = 2;
        set.add(new Box(2));

        System.out.println(cache.size() + " " + set.size() + " " + set.contains(b) + " " + set.remove(new Box(1)));
    }
}
