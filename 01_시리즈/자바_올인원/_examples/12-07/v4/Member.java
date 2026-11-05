import java.io.Serializable;

/** v4 — v3 + 새 필드 email, 메서드 추가 (UID는 그대로 1L) */
public class Member implements Serializable {
    private static final long serialVersionUID = 1L;
    String name;
    int age;
    String email;
    public Member(String name, int age) { this.name = name; this.age = age; this.email = name + "@example.com"; }
    public String greet() { return "안녕하세요, " + name; }
    @Override public String toString() { return "Member[name=" + name + ", age=" + age + ", email=" + email + "]"; }
}
