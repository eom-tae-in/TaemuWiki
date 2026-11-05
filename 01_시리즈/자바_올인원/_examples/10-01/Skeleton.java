import java.util.*;

/** 골격 구현(AbstractList): get과 size 두 개만 만들면 List의 나머지 수십 개 메서드가 따라온다 */
public class Skeleton {
    static List<Integer> range(int from, int to) {
        return new AbstractList<>() {
            @Override public Integer get(int i) { Objects.checkIndex(i, size()); return from + i; }
            @Override public int size() { return to - from; }
        };
    }
    public static void main(String[] args) {
        List<Integer> r = range(1, 11);
        System.out.println("① " + r + " size=" + r.size() + " contains(7)=" + r.contains(7) + " indexOf(4)=" + r.indexOf(4));
        System.out.println("② subList(2,5)=" + r.subList(2, 5) + ", equals(List.of(1..10))=" + r.equals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10))
                + ", hashCode 같음? " + (r.hashCode() == List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10).hashCode()));
        int sum = 0; for (int x : r) sum += x;
        System.out.println("③ for-each 합계=" + sum + ", stream 최댓값=" + r.stream().max(Integer::compare).orElseThrow()
                + ", Collections.binarySearch(r, 8)=" + Collections.binarySearch(r, 8));
        try { r.add(11); } catch (UnsupportedOperationException e) { System.out.println("④ add → UnsupportedOperationException (AbstractList의 기본 구현)"); }
        System.out.println("⑤ RandomAccess? " + (r instanceof RandomAccess) + " — 만든 클래스: " + r.getClass().getSuperclass().getSimpleName());
    }
}
