package model;

import orm.Session.Table;

@Table("member")
public class Member {
    public Long id;
    public String name;
    public Long teamId;

    public Member() { }
    public Member(Long id, String name, Long teamId) { this.id = id; this.name = name; this.teamId = teamId; }
}
