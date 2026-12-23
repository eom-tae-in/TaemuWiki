package cafe.member;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class MemoryMemberRepository implements MemberRepository {
    private final Map<String, Member> store = new ConcurrentHashMap<>();

    @Override
    public void save(Member member) {
        store.put(member.name(), member);
    }

    @Override
    public Optional<Member> findByName(String name) {
        return Optional.ofNullable(store.get(name));
    }
}
