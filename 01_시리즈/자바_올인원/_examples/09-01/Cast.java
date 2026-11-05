import java.util.*;

/** 손으로 쓴 캐스팅과 제네릭이 넣어 주는 캐스팅 — 바이트코드는 같다 */
public class Cast {
    @SuppressWarnings("rawtypes")
    static String rawFirst(List list) { return (String) list.get(0); }
    static String genericFirst(List<String> list) { return list.get(0); }
}
