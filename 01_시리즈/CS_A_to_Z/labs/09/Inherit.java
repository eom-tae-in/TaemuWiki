import java.util.*;

/** 상속은 부모의 "내부 사정"에 기대요. 합성은 공개된 약속에만 기대요. */
public class Inherit {
    // region code
    static class CountingSet<E> extends HashSet<E> {              // 상속: 추가된 횟수를 세고 싶어요
        int added = 0;
        @Override public boolean add(E e) { added++; return super.add(e); }
        @Override public boolean addAll(Collection<? extends E> c) { added += c.size(); return super.addAll(c); }
    }

    static class CountingBox<E> {                                 // 합성: Set을 안에 두고 시켜요
        private final Set<E> inside = new HashSet<>();
        int added = 0;
        boolean add(E e) { added++; return inside.add(e); }
        boolean addAll(Collection<? extends E> c) { added += c.size(); return inside.addAll(c); }
    }
    // endregion

    public static void main(String[] args) {
        var a = new CountingSet<String>();
        a.addAll(List.of("B17", "B18", "B19"));
        var b = new CountingBox<String>();
        b.addAll(List.of("B17", "B18", "B19"));
        System.out.println("세 개를 넣었을 때  상속 " + a.added + "번,  합성 " + b.added + "번");
    }
}
