package cafe.member;

public record MemberView(Long id, String name, Grade grade, Role role) {
    static MemberView from(Member member) {
        return new MemberView(member.id(), member.name(), member.grade(), member.role());
    }
}
