import java.util.*;
import java.util.stream.*;

/** 컬렉션 구현체마다 어떤 인터페이스를 구현하는지 리플렉션으로 펼쳐 보기 */
public class Hierarchy {
    static final List<Class<?>> KEY = List.of(Iterable.class, Collection.class, SequencedCollection.class,
            List.class, Set.class, SequencedSet.class, SortedSet.class, NavigableSet.class, Queue.class, Deque.class,
            Map.class, SequencedMap.class, SortedMap.class, NavigableMap.class, RandomAccess.class);

    static Set<Class<?>> allInterfaces(Class<?> c) {
        Set<Class<?>> out = new LinkedHashSet<>();
        for (Class<?> k = c; k != null; k = k.getSuperclass())
            for (Class<?> i : k.getInterfaces()) collect(i, out);
        return out;
    }
    static void collect(Class<?> i, Set<Class<?>> out) {
        if (out.add(i)) for (Class<?> p : i.getInterfaces()) collect(p, out);
    }

    public static void main(String[] args) {
        List<Class<?>> impls = List.of(ArrayList.class, LinkedList.class, ArrayDeque.class, PriorityQueue.class,
                HashSet.class, LinkedHashSet.class, TreeSet.class,
                HashMap.class, LinkedHashMap.class, TreeMap.class);
        for (Class<?> c : impls) {
            Set<Class<?>> all = allInterfaces(c);
            String names = KEY.stream().filter(all::contains).map(Class::getSimpleName).collect(Collectors.joining(" "));
            System.out.printf("%-14s ← %s%n", c.getSimpleName(), names);
        }
        System.out.println("인터페이스 상속: List ← " + Arrays.stream(List.class.getInterfaces()).map(Class::getSimpleName).toList()
                + ", Deque ← " + Arrays.stream(Deque.class.getInterfaces()).map(Class::getSimpleName).toList()
                + ", NavigableMap ← " + Arrays.stream(NavigableMap.class.getInterfaces()).map(Class::getSimpleName).toList());
        System.out.println("Map은 Collection인가? " + Collection.class.isAssignableFrom(HashMap.class)
                + ", Iterable인가? " + Iterable.class.isAssignableFrom(HashMap.class));
    }
}
