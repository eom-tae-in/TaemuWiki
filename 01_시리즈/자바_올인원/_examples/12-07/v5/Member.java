import java.io.Serializable;

/** v5 — UID는 1L인데 age의 타입을 int → long으로 바꿈 */
public class Member implements Serializable {
    private static final long serialVersionUID = 1L;
    String name;
    long age;
    public Member(String name, long age) { this.name = name; this.age = age; }
    @Override public String toString() { return "Member[name=" + name + ", age=" + age + "]"; }
}
