package cafe.member;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Member {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Enumerated(EnumType.STRING)
    private Grade grade;
    @Enumerated(EnumType.STRING)
    private Role role;

    protected Member() {
    }

    public Member(String name, Grade grade) {
        this.name = name;
        this.grade = grade;
        this.role = Role.CUSTOMER;                  // 점주는 가입으로 될 수 없어요
    }

    public Long id() { return id; }

    public String name() { return name; }

    public Grade grade() { return grade; }

    public Role role() { return role; }
}
