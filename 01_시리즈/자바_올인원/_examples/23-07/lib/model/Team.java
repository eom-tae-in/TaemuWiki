package model;

import java.util.List;
import orm.Session.OneToMany;
import orm.Session.Table;

/** JPA 엔티티처럼: 기본 생성자, 바꿀 수 있는 필드, 컬렉션은 지연 로딩. */
@Table("team")
public class Team {
    public Long id;
    public String name;
    @OneToMany(target = Member.class, joinColumn = "team_id")
    public List<Member> members;

    public Team() { }
    public Team(Long id, String name) { this.id = id; this.name = name; }
}
