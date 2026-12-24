package shop;

import org.jspecify.annotations.Nullable;

import java.util.Map;

public class Members {
    record Member(String name, @Nullable String email) {}

    private final Map<String, Member> byEmail = Map.of("momo@shop.com", new Member("모모", "momo@shop.com"));

    @Nullable Member findByEmail(String email) {
        return byEmail.get(email);
    }

    String greet(String email) {
        return "안녕 " + findByEmail(email).name();         // ① 검사 없이 역참조
    }

    String domain(Member m) {
        return m.email().split("@")[1];                     // ② @Nullable 필드를 검사 없이
    }

    Member newGuest() {
        return new Member(null, null);                      // ③ name은 null 불가 (email은 괜찮음)
    }

    String safeGreet(String email) {
        Member m = findByEmail(email);
        return m == null ? "안녕 손님" : "안녕 " + m.name();  // 검사했으니 통과
    }
}
