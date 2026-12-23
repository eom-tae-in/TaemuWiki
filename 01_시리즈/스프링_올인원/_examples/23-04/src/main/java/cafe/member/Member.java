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

    protected Member() {
    }

    public Member(String name, Grade grade) {
        this.name = name;
        this.grade = grade;
    }

    public Long id() { return id; }

    public String name() { return name; }

    public Grade grade() { return grade; }
}
