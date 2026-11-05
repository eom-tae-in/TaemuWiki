import java.lang.reflect.*;
import java.util.*;

/** 10-17 ⑧ — 원소 3개짜리 컬렉션의 '그릇' 크기(원소 Integer는 빼고). 
 *  실행: java -javaagent:../10-02/agent/size-agent.jar --add-opens java.base/java.util=ALL-UNNAMED -cp out:../10-02/agent/out Sizes17 */
public class Sizes17 {
    static long deep(Object root) throws Exception {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Object> todo = new ArrayDeque<>(List.of(root));
        long total = 0;
        while (!todo.isEmpty()) {
            Object o = todo.pop();
            if (o == null || o instanceof Integer || o instanceof Class || !seen.add(o)) continue;
            total += SizeAgent.sizeOf(o);
            if (o instanceof Object[] arr) { for (Object e : arr) if (e != null) todo.push(e); continue; }
            for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass())
                for (Field f : c.getDeclaredFields())
                    if (!Modifier.isStatic(f.getModifiers()) && !f.getType().isPrimitive()) { f.setAccessible(true); Object v = f.get(o); if (v != null) todo.push(v); }
        }
        return total;
    }

    public static void main(String[] args) throws Exception {
        List<Integer> al = new ArrayList<>(); al.add(1); al.add(2); al.add(3);
        Set<Integer> hs = new HashSet<>(); hs.add(1); hs.add(2); hs.add(3);
        Map<Integer, Integer> hm = new HashMap<>(); hm.put(1, 1); hm.put(2, 2); hm.put(3, 3);
        System.out.printf("⑧ 원소 3개의 그릇: ArrayList %dB → List.of %dB · HashSet %dB → Set.of %dB · HashMap %dB → Map.of %dB · List.of(1, 2) %dB%n",
                deep(al), deep(List.of(1, 2, 3)), deep(hs), deep(Set.of(1, 2, 3)), deep(hm), deep(Map.of(1, 1, 2, 2, 3, 3)), deep(List.of(1, 2)));
    }
}
