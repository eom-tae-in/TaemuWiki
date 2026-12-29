import java.util.*;

/** 바꿀 수 없는 객체인 줄 알았는데 바뀌는 경우와, 진짜로 막는 방법이에요. */
public class Immutable {
    // region code
    record Loose(String userId, List<String> bikes) {}
    record Tight(String userId, List<String> bikes) {
        Tight { bikes = List.copyOf(bikes); }                    // 받은 순간의 내용을 복사해 둬요
        Tight with(String bike) {                                // 바꾸는 대신 새것을 만들어요
            var more = new ArrayList<>(bikes); more.add(bike);
            return new Tight(userId, more);
        }
    }
    // endregion

    public static void main(String[] args) {
        var list = new ArrayList<>(List.of("B17"));
        var loose = new Loose("U1", list);
        var tight = new Tight("U1", list);
        list.add("B18");                                          // 원본 목록을 나중에 고침
        System.out.println("그냥 record   " + loose.bikes());
        System.out.println("복사한 record " + tight.bikes() + "  새로 만든 것 " + tight.with("B19").bikes());
        try { tight.bikes().add("B20"); } catch (UnsupportedOperationException e) { System.out.println("꺼낸 목록을 고치려 하면 " + e.getClass().getSimpleName()); }
    }
}
