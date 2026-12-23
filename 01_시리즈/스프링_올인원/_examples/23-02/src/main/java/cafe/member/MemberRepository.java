package cafe.member;

import java.util.Optional;

public interface MemberRepository {
    void save(Member member);

    Optional<Member> findByName(String name);
}
