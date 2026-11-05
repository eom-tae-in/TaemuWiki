import java.lang.reflect.Array;
import java.util.*;
import java.util.function.*;

/** 제네릭의 한계를 넘는 기본 우회법: Supplier, Class<T>, Array.newInstance, Class.cast */
public class Workarounds {
    // ① new T() 대신: 만드는 방법(Supplier)을 받는다
    static <T> List<T> fill(int n, Supplier<? extends T> maker) {
        List<T> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(maker.get());
        return list;
    }

    // ② new T() 대신: Class<T>를 받아 리플렉션으로 만든다
    static <T> T create(Class<T> type) throws ReflectiveOperationException {
        return type.getDeclaredConstructor().newInstance();
    }

    // ③ new T[n] 대신: Class<T>로 진짜 T[]를 만든다
    @SuppressWarnings("unchecked")
    static <T> T[] newArray(Class<T> type, int n) {
        return (T[]) Array.newInstance(type, n);
    }

    // ④ (E[]) new Object[n] — 안에서만 쓰면 안전, 밖으로 내보내면 터진다
    static class Stack<E> {
        @SuppressWarnings("unchecked")
        private E[] items = (E[]) new Object[4];
        private int size;
        void push(E e) { items[size++] = e; }
        E[] toArray() { return Arrays.copyOf(items, size); }                    // 실제로는 Object[]
        E[] toArray(IntFunction<E[]> gen) { E[] a = gen.apply(size); System.arraycopy(items, 0, a, 0, size); return a; }
    }

    // ⑤ (T) 캐스트는 검사하지 않는다 — Class.cast는 검사한다
    @SuppressWarnings("unchecked")
    static <T> T uncheckedCast(Object o) { return (T) o; }

    public static void main(String[] args) throws Exception {
        List<StringBuilder> sbs = fill(3, StringBuilder::new);
        System.out.println("① fill(3, StringBuilder::new) → " + sbs.size() + "개, 원소 클래스 " + sbs.get(0).getClass().getSimpleName());

        ArrayList<?> made = create(ArrayList.class);
        System.out.println("② create(ArrayList.class) → " + made.getClass().getName() + " " + made);

        String[] names = newArray(String.class, 2);
        System.out.println("③ newArray(String.class, 2) → " + names.getClass().getSimpleName() + " 길이 " + names.length);

        Stack<String> st = new Stack<>();
        st.push("가"); st.push("나");
        try {
            String[] arr = st.toArray();
            System.out.println("④ " + arr.length);
        } catch (ClassCastException e) {
            System.out.println("④ String[] arr = st.toArray() → " + e.getMessage().replaceAll(" \\(.*", ""));
        }
        Object[] ok = st.toArray();                                                   // Object[]로 받으면 캐스트가 없다
        System.out.println("   Object[]로 받으면 → " + Arrays.toString(ok) + " (" + ok.getClass().getSimpleName() + ")");
        System.out.println("   toArray(String[]::new) → " + Arrays.toString(st.toArray(String[]::new)) + " (" + st.toArray(String[]::new).getClass().getSimpleName() + ")");

        Object o = "문자열";
        try {
            Object stillString = Workarounds.<Integer>uncheckedCast(o);              // 여기선 안 터진다
            System.out.println("⑤ uncheckedCast(\"문자열\")을 Object로 받기 → 통과: " + stillString);
            Integer wrong = Workarounds.<Integer>uncheckedCast(o);                    // Integer로 받는 순간 터진다
            System.out.println(wrong);
        } catch (ClassCastException e) {
            System.out.println("   Integer로 받기 → " + e.getMessage().replaceAll(" \\(.*", ""));
        }
        try {
            Integer.class.cast(o);
        } catch (ClassCastException e) {
            System.out.println("   Integer.class.cast(\"문자열\") → " + e.getMessage());
        }
    }
}
