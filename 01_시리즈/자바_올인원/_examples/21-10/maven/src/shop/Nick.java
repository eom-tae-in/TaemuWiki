package shop;

import org.jspecify.annotations.Nullable;

import java.util.Map;

// 널 검사기(NullAway)가 볼 예제: 표시가 없으면 "널 아님"이 기본
public class Nick {
    static final Map<Long, String> NICKS = Map.of(1L, "momo");

    static @Nullable String findNickname(long userId) {
        return NICKS.get(userId);
    }

    static String greet(long id) {
        return "안녕 " + findNickname(id).toUpperCase();              // 검사 없이 역참조
    }

    static String greetSafely(long id) {
        String nick = findNickname(id);
        return nick == null ? "안녕 손님" : "안녕 " + nick.toUpperCase();
    }

    static String fallback(long id) {
        return findNickname(id);                                      // 널 아님으로 약속한 반환에 널일 수 있는 값
    }
}
