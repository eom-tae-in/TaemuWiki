import java.util.ArrayList;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.List;

public class Quiz {
    abstract static class Base {
        Base() { System.out.print(describe() + " "); }
        abstract String describe();
    }

    static class Child extends Base {
        private final String name;
        private final int level = 3;

        Child() {
            super();
            name = "child";
        }

        String describe() { return name + ":" + level; }
    }

    record P(String name, int age) { }

    public static void main(String[] args) {
        System.out.println(new Child().describe());

        List<Runnable> listeners = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        listeners.add(() -> sb.append("a"));
        listeners.add(() -> {
            sb.append("b");
            listeners.add(() -> sb.append("c"));
        });
        listeners.add(() -> sb.append("d"));
        try {
            for (Runnable r : listeners) r.run();
        } catch (ConcurrentModificationException e) {
            sb.append("!");
        }
        System.out.println(sb + " " + listeners.size());

        List<P> people = new ArrayList<>(List.of(new P("kim", 30), new P("lee", 25), new P("park", 30), new P("choi", 25)));
        people.sort(Comparator.comparingInt(P::age).reversed().thenComparing(P::name));
        System.out.println(people.stream().map(P::name).toList());
    }
}
