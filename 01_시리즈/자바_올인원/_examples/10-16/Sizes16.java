import java.lang.reflect.Field;
import java.util.*;

/** 10-16 ⑨ — 열거형 키 7개를 담은 맵의 '그릇' 크기. 실행: java -javaagent:../10-02/agent/size-agent.jar --add-opens java.base/java.util=ALL-UNNAMED -cp out:../10-02/agent/out Sizes16 */
public class Sizes16 {
    enum Day { MON, TUE, WED, THU, FRI, SAT, SUN }

    static long size(Object o) { return o == null ? 0 : SizeAgent.sizeOf(o); }

    static Object get(Object o, Class<?> c, String name) throws Exception {
        Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(o);
    }

    public static void main(String[] args) throws Exception {
        HashMap<Day, Integer> hm = new HashMap<>();
        EnumMap<Day, Integer> em = new EnumMap<>(Day.class);
        IdentityHashMap<Day, Integer> im = new IdentityHashMap<>();
        TreeMap<Day, Integer> tm = new TreeMap<>();
        for (Day d : Day.values()) { hm.put(d, 1); em.put(d, 1); im.put(d, 1); tm.put(d, 1); }

        long h = size(hm) + size(get(hm, HashMap.class, "table"));
        for (Object e : hm.entrySet()) h += size(e);
        long e = size(em) + size(get(em, EnumMap.class, "vals"));       // keyUniverse 배열은 같은 열거형의 EnumMap끼리 공유
        long i = size(im) + size(get(im, IdentityHashMap.class, "table"));
        long t = size(tm);
        for (Object en : tm.entrySet()) t += size(en);
        System.out.printf("⑨ 키 7개의 그릇: HashMap %dB · TreeMap %dB · IdentityHashMap %dB · EnumMap %dB (keyUniverse 공유 배열 %dB 별도)%n",
                h, t, i, e, size(get(em, EnumMap.class, "keyUniverse")));
    }
}
