import java.util.*;

/** Iterator·ListIterator 손으로 다루기, 직접 만든 Iterable */
public class Iterators {
    /** from 이상 to 미만의 정수를 '계산해서' 내주는 Iterable — 저장 공간 없음 */
    record Range(int from, int to) implements Iterable<Integer> {
        @Override public Iterator<Integer> iterator() {
            return new Iterator<>() {
                int next = from;
                @Override public boolean hasNext() { return next < to; }
                @Override public Integer next() {
                    if (!hasNext()) throw new NoSuchElementException();
                    return next++;
                }
            };
        }
    }

    public static void main(String[] args) {
        // ① 직접 만든 Iterable도 for-each에 쓸 수 있다
        StringBuilder sb = new StringBuilder();
        for (int i : new Range(3, 8)) sb.append(i).append(' ');
        System.out.println("① for (int i : new Range(3, 8)) → " + sb.toString().trim());

        // ② 반복자는 일회용, Iterable은 몇 번이든 새 반복자를 만든다
        Range r = new Range(0, 3);
        Iterator<Integer> it = r.iterator();
        while (it.hasNext()) it.next();
        System.out.println("② 다 쓴 반복자 hasNext()=" + it.hasNext() + ", 새 반복자 hasNext()=" + r.iterator().hasNext());
        try { it.next(); } catch (NoSuchElementException e) { System.out.println("   다 쓴 반복자에 next() → NoSuchElementException"); }

        // ③ Iterator.remove: 반복하면서 안전하게 지우기
        List<String> words = new ArrayList<>(List.of("사과", "", "배", "", "감"));
        for (Iterator<String> w = words.iterator(); w.hasNext(); ) if (w.next().isEmpty()) w.remove();
        System.out.println("③ iterator.remove()로 빈 문자열 제거 → " + words);
        try { new Range(0, 2).iterator().remove(); }
        catch (UnsupportedOperationException e) { System.out.println("   Range의 반복자 remove() → UnsupportedOperationException (Iterator.remove의 기본 구현)"); }

        // ④ ListIterator: 양방향, 제자리 바꾸기·끼워 넣기
        List<String> todo = new ArrayList<>(List.of("기획", "개발", "배포"));
        ListIterator<String> li = todo.listIterator();
        while (li.hasNext()) {
            String s = li.next();
            if (s.equals("개발")) { li.set("개발(완료)"); li.add("테스트"); }
        }
        StringBuilder back = new StringBuilder();
        while (li.hasPrevious()) back.append(li.previousIndex()).append(':').append(li.previous()).append(' ');
        System.out.println("④ set·add 후 → " + todo + " / 거꾸로 → " + back.toString().trim());

        // ⑤ Map 반복: entrySet으로 키와 값을 한 번에
        Map<String, Integer> stock = new TreeMap<>(Map.of("사과", 3, "배", 5));
        StringBuilder m = new StringBuilder();
        for (Map.Entry<String, Integer> e : stock.entrySet()) m.append(e.getKey()).append('=').append(e.getValue()).append(' ');
        stock.forEach((k, v) -> m.append('[').append(k).append(v).append(']'));
        System.out.println("⑤ entrySet → " + m);

        // ⑥ forEachRemaining: 남은 것만 한꺼번에
        Iterator<Integer> it2 = new Range(1, 6).iterator();
        it2.next(); it2.next();
        List<Integer> rest = new ArrayList<>();
        it2.forEachRemaining(rest::add);
        System.out.println("⑥ 두 개 꺼낸 뒤 forEachRemaining → " + rest);
    }
}
