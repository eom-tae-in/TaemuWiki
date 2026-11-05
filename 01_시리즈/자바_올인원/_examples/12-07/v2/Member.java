import java.io.Serializable;

/** v2 — v1에 public 메서드 하나만 추가 (필드는 그대로) */
public class Member implements Serializable {
    String name;
    int age;
    public Member(String name, int age) { this.name = name; this.age = age; }
    public String greet() { return "안녕하세요, " + name; }
    @Override public String toString() { return "Member[name=" + name + ", age=" + age + "]"; }
}
