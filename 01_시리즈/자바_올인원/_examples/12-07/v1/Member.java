import java.io.Serializable;

/** v1 — serialVersionUID를 적지 않음 */
public class Member implements Serializable {
    String name;
    int age;
    public Member(String name, int age) { this.name = name; this.age = age; }
    @Override public String toString() { return "Member[name=" + name + ", age=" + age + "]"; }
}
