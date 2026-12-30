import java.util.*;

/** 목록의 오른쪽부터 읽어서, 우리 프록시가 아닌 첫 주소를 손님으로 골라요.  java Guest.java "목록" 연결한_상대 */
class Guest {
    static final Set<String> OURS = Set.of("10.0.0.50", "198.51.100.7");      // 우리 로드밸런서와 CDN

    static String of(String peer, String list) {
        var seen = new ArrayList<>(List.of(list.split("\\s*,\\s*")));
        seen.add(peer);                                    // 연결한 상대가 가장 오른쪽이에요
        for (String a : seen.reversed())
            if (!OURS.contains(a)) return a;               // 우리 것이 아니면 멈춰요
        return peer;
    }

    void main(String[] a) { System.out.println(of(a[1], a[0])); }
}
