import java.util.*;

/**
 * 04-21 실습 — 상속은 부모의 "구현 세부"에 묶인다: HashSet 카운터, Properties·Stack의 실수, 합성으로 고치기
 *   java Composition.java
 */
public class Composition {
    // ❌ 상속으로 "추가된 원소 수" 세기
    static class InstrumentedHashSet<E> extends HashSet<E> {
        int addCount = 0;
        @Override public boolean add(E e) { addCount++; return super.add(e); }
        @Override public boolean addAll(Collection<? extends E> c) { addCount += c.size(); return super.addAll(c); }
    }

    // ✅ 합성 + 위임: Set을 "가지고" 일을 맡긴다
    static class ForwardingSet<E> implements Set<E> {
        private final Set<E> s;                                   // 부품
        ForwardingSet(Set<E> s) { this.s = s; }
        public boolean add(E e) { return s.add(e); }               // 위임(forwarding)
        public boolean addAll(Collection<? extends E> c) { return s.addAll(c); }
        public int size() { return s.size(); }
        public boolean isEmpty() { return s.isEmpty(); }
        public boolean contains(Object o) { return s.contains(o); }
        public Iterator<E> iterator() { return s.iterator(); }
        public Object[] toArray() { return s.toArray(); }
        public <T> T[] toArray(T[] a) { return s.toArray(a); }
        public boolean remove(Object o) { return s.remove(o); }
        public boolean containsAll(Collection<?> c) { return s.containsAll(c); }
        public boolean retainAll(Collection<?> c) { return s.retainAll(c); }
        public boolean removeAll(Collection<?> c) { return s.removeAll(c); }
        public void clear() { s.clear(); }
        @Override public boolean equals(Object o) { return s.equals(o); }
        @Override public int hashCode() { return s.hashCode(); }
        @Override public String toString() { return s.toString(); }
    }
    static class InstrumentedSet<E> extends ForwardingSet<E> {    // 상속은 "내가 만든" 전달 클래스만
        int addCount = 0;
        InstrumentedSet(Set<E> s) { super(s); }
        @Override public boolean add(E e) { addCount++; return super.add(e); }
        @Override public boolean addAll(Collection<? extends E> c) { addCount += c.size(); return super.addAll(c); }
    }

    public static void main(String[] args) {
        InstrumentedHashSet<String> bad = new InstrumentedHashSet<>();
        bad.addAll(List.of("가", "나", "다"));
        System.out.println("상속 카운터: addAll(3개) 후 addCount = " + bad.addCount + "   ← HashSet.addAll이 내부에서 add를 부름");

        InstrumentedSet<String> good = new InstrumentedSet<>(new HashSet<>());
        good.addAll(List.of("가", "나", "다"));
        System.out.println("합성 카운터: addAll(3개) 후 addCount = " + good.addCount);
        InstrumentedSet<String> tree = new InstrumentedSet<>(new TreeSet<>());   // 어떤 Set이든 감쌀 수 있음
        tree.addAll(List.of("다", "가", "나"));
        System.out.println("TreeSet 감싸기: " + tree + ", addCount = " + tree.addCount);

        // JDK 자신의 실수 1: Properties extends Hashtable<Object,Object>
        Properties p = new Properties();
        p.put("port", 8080);                                      // 부모의 put: 아무 타입이나 들어감
        System.out.println("Properties.getProperty(\"port\") = " + p.getProperty("port") + "   ← 문자열이 아니라서 못 찾음");
        // JDK 자신의 실수 2: Stack extends Vector
        Stack<String> st = new Stack<>();
        st.push("아래"); st.push("위");
        st.insertElementAt("새치기", 0);                          // 부모(Vector)의 메서드로 맨 아래에 끼워 넣기
        System.out.println("Stack = " + st + "   ← 스택인데 중간·바닥 조작 가능");
    }
}
