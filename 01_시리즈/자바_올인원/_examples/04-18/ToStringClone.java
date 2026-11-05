import java.util.Arrays;

/**
 * 04-18 실습 — toString 잘 쓰기, clone의 함정과 대안
 *   java ToStringClone.java
 */
public class ToStringClone {
    static final class Member {
        private final long id;
        private final String email;
        private final String password;                     // 민감 정보!
        Member(long id, String email, String password) { this.id = id; this.email = email; this.password = password; }
        @Override public String toString() {
            return "Member[id=" + id + ", email=" + mask(email) + "]";   // 비밀번호는 빼고, 이메일은 가림
        }
        private static String mask(String e) { int at = e.indexOf('@'); return e.charAt(0) + "***" + e.substring(at); }
    }
    record Point(int x, int y) {}

    // clone의 함정: 생성자를 거치지 않고, 얕게 복사
    static class Team implements Cloneable {
        String name;
        String[] members;
        Team(String name, String... members) {
            this.name = name; this.members = members;
            System.out.println("    (Team 생성자 실행)");
        }
        @Override public Team clone() {
            try { return (Team) super.clone(); }              // 필드를 그대로 복사(얕은 복사)
            catch (CloneNotSupportedException e) { throw new AssertionError(e); }
        }
        Team(Team other) {                                     // 대안: 복사 생성자 (깊게, 명시적으로)
            this(other.name, other.members.clone());
        }
    }
    static class NotCloneable { @Override protected Object clone() throws CloneNotSupportedException { return super.clone(); } }

    public static void main(String[] args) throws Exception {
        System.out.println("toString:");
        System.out.println("  " + new Member(7, "taein@example.com", "p@ssw0rd!"));
        System.out.println("  " + new Point(1, 2) + "   ← record는 자동");
        Object nothing = null;
        System.out.println("  null 출력 → " + nothing + "   (문자열 연결은 String.valueOf로 null을 \"null\"로)");

        System.out.println("clone:");
        Team a = new Team("백엔드", "민지", "태인");
        Team b = a.clone();                                    // 생성자 출력이 안 나옴!
        b.members[0] = "바뀜";
        System.out.println("  b.members[0] 바꾼 뒤 a.members = " + Arrays.toString(a.members) + "   ← 배열을 공유(얕은 복사)");
        Team c = new Team(a);
        c.members[1] = "독립";
        System.out.println("  복사 생성자 뒤 a.members = " + Arrays.toString(a.members) + ", c.members = " + Arrays.toString(c.members));
        try { new NotCloneable().clone(); }
        catch (CloneNotSupportedException e) { System.out.println("  Cloneable 없이 clone() → " + e); }
        int[] arr = {1, 2, 3};
        int[] copy = arr.clone();                              // 배열의 clone은 쓸 만함
        copy[0] = 99;
        System.out.println("  배열 clone: arr = " + Arrays.toString(arr) + ", copy = " + Arrays.toString(copy));
    }
}
