import java.util.*;

public class Errors {
    public static void main(String[] args) {
        List<String> strings = new ArrayList<>();
        List<Object> objects = strings;                 // (a) 무공변: 대입 불가

        List<? extends Number> nums = new ArrayList<Integer>();
        nums.add(1);                                    // (b) 무엇의 리스트인지 몰라서 넣을 수 없다
        Number n = nums.get(0);                         //     꺼내는 건 OK

        List<? super Integer> sink = new ArrayList<Number>();
        sink.add(1);                                    //     넣는 건 OK
        Integer i = sink.get(0);                        // (c) 꺼낸 건 Object일 뿐

        List<?> any = strings;
        any.add("x");                                   // (d) ? 리스트에는 null 말고 못 넣는다
    }
}
