// 노트: 40-04_코틀린에서_자바_호출하기
package interop.library;

// region member
public class Member {
    private String name;
    private boolean active = true;

    public Member(String name) { this.name = name; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String findNickname() { return null; }
}
// endregion
