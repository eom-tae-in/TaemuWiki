import java.io.Serializable;

/** v3 — v1 + serialVersionUID = 1L */
public class Member implements Serializable {
    private static final long serialVersionUID = 1L;
    String name;
    int age;
    public Member(String name, int age) { this.name = name; this.age = age; }
    @Override public String toString() { return "Member[name=" + name + ", age=" + age + "]"; }
}
