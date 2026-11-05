import java.util.*;

/** 입구에서 막기: Objects의 null·범위 검사 도우미들 */
public class FailFast {
    record Member(String id, String email, List<String> roles) {
        Member {
            Objects.requireNonNull(id, "id");                                         // 메시지 = 이름
            Objects.requireNonNull(email, () -> "회원 " + id + "의 이메일이 없어요");   // 비싼 메시지는 Supplier로
            roles = List.copyOf(Objects.requireNonNullElse(roles, List.of()));        // null이면 기본값 (9+)
        }
    }
    public static void main(String[] args) {
        System.out.println(new Member("m1", "a@b.c", null));
        try { new Member(null, "a@b.c", List.of()); } catch (NullPointerException e) { System.out.println("① " + e.getMessage()); }
        try { new Member("m2", null, List.of()); } catch (NullPointerException e) { System.out.println("② " + e.getMessage()); }
        try { new Member("m3", "x@y.z", Arrays.asList("ADMIN", null)); } catch (NullPointerException e) { System.out.println("③ List.copyOf가 null 원소 거부: " + e.getClass().getSimpleName()); }

        try { Objects.checkIndex(5, 3); } catch (IndexOutOfBoundsException e) { System.out.println("④ checkIndex(5, 3) → " + e.getMessage()); }
        System.out.println("⑤ Objects.toString(null, \"(없음)\") → " + Objects.toString(null, "(없음)"));
        System.out.println("⑥ Optional.ofNullable(map.get(k)).orElse(0) → "
            + Optional.ofNullable(new HashMap<String, Integer>().get("k")).orElse(0));
        try { Optional.of(null); } catch (NullPointerException e) { System.out.println("⑦ Optional.of(null) → NPE (null이면 ofNullable)"); }
    }
}
