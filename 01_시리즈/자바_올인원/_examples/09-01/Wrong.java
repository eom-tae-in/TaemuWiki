import java.util.*;

public class Wrong {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>();
        names.add(42);                                   // 컴파일 오류: 넣는 곳에서 바로 잡힌다
    }
}
