import java.util.*;

/** 제네릭: 무엇을 담는지 타입에 적고, 컴파일러가 넣을 때 검사하고, 꺼낼 때 캐스팅을 대신 넣는다 */
public class After {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>();
        names.add("김자바");
        names.add("이스칼라");
        int total = 0;
        for (String n : names) total += n.length();     // 캐스팅 없음
        System.out.println("글자 수 합 = " + total);
    }
}
