import java.time.LocalTime;
import java.util.*;

/** NavigableMap: "가장 가까운 키" 찾기와 범위 뷰 — TreeMap이 HashMap으로는 못 하는 일 */
public class Navi {
    public static void main(String[] args) {
        // ① 구간 요금표: 이용 시간(분) 이상이면 그 요금 — floorEntry
        TreeMap<Integer, Integer> fee = new TreeMap<>(Map.of(0, 1000, 30, 2000, 60, 3500, 120, 6000));
        StringBuilder sb = new StringBuilder();
        for (int m : new int[]{0, 29, 30, 95, 500}) sb.append(m).append("분→").append(fee.floorEntry(m).getValue()).append("원 ");
        System.out.println("① floorEntry 요금표: " + sb.toString().trim());

        // ② 네 가지 가까운 키
        TreeMap<Integer, String> t = new TreeMap<>(Map.of(10, "a", 20, "b", 30, "c"));
        System.out.println("② 20 기준: lower=" + t.lowerKey(20) + " floor=" + t.floorKey(20) + " ceiling=" + t.ceilingKey(20) + " higher=" + t.higherKey(20)
                + " / 22 기준: floor=" + t.floorKey(22) + " ceiling=" + t.ceilingKey(22) + " / 5 기준: floor=" + t.floorKey(5));

        // ③ 범위 뷰: 원본과 연결된 창, 범위 밖은 넣을 수 없다
        TreeMap<LocalTime, String> day = new TreeMap<>();
        day.put(LocalTime.of(9, 0), "회의"); day.put(LocalTime.of(10, 30), "리뷰"); day.put(LocalTime.of(13, 0), "점심"); day.put(LocalTime.of(15, 0), "배포");
        NavigableMap<LocalTime, String> morning = day.subMap(LocalTime.of(9, 0), true, LocalTime.of(12, 0), false);
        day.put(LocalTime.of(11, 0), "면접");                                        // 원본에 넣으면 뷰에 보인다
        System.out.print("③ 오전 뷰 " + morning);
        try { morning.put(LocalTime.of(14, 0), "운동"); }
        catch (IllegalArgumentException e) { System.out.println(" / 뷰에 14:00 넣기 → IllegalArgumentException: " + e.getMessage()); }

        // ④ 순위표: 점수 내림차순, 특정 점수 이상 인원
        TreeMap<Integer, String> board = new TreeMap<>(Comparator.reverseOrder());
        board.put(870, "민수"); board.put(990, "지영"); board.put(760, "도윤"); board.put(910, "서연");
        System.out.println("④ 순위 " + board + ", 900점 이상 " + board.headMap(900, true).size() + "명, 1등 " + board.firstEntry());

        // ⑤ 작은 것부터 하나씩 꺼내기
        TreeMap<Integer, String> jobs = new TreeMap<>(Map.of(3, "C", 1, "A", 2, "B"));
        StringBuilder order = new StringBuilder();
        while (!jobs.isEmpty()) order.append(jobs.pollFirstEntry().getValue());
        System.out.println("⑤ pollFirstEntry 반복 → " + order);

        // ⑥ null 키
        try { new TreeMap<String, Integer>().put(null, 1); }
        catch (NullPointerException e) { System.out.println("⑥ 자연 순서 TreeMap.put(null) → NullPointerException (compareTo를 부를 수 없어서)"); }
        TreeMap<String, Integer> nullable = new TreeMap<>(Comparator.nullsFirst(Comparator.naturalOrder()));
        nullable.put(null, 0); nullable.put("a", 1);
        System.out.println("   nullsFirst 비교자면 → " + nullable);
    }
}
