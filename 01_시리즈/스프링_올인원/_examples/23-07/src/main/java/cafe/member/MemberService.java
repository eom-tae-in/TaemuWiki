package cafe.member;

import cafe.common.ConflictException;
import cafe.common.NotFoundException;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MemberService {
    private final MemberRepository members;
    private final LoginKeyRepository keys;

    public MemberService(MemberRepository members, LoginKeyRepository keys) {
        this.members = members;
        this.keys = keys;
    }

    /** 비밀번호는 이미 해시로 바뀐 채로 들어와요. */
    @Transactional
    public MemberView join(String loginId, String encodedPassword, String name) {
        try {
            Member member = members.save(new Member(name, Grade.BASIC));
            keys.saveAndFlush(LoginKey.password(member, loginId, encodedPassword));
            return MemberView.from(member);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("이미 쓰는 아이디예요: " + loginId);
        }
    }

    /** 처음 온 카카오 손님은 그 자리에서 회원이 돼요. */
    @Transactional
    public MemberView findOrJoin(Provider provider, String providerId, String name) {
        return keys.findByProviderAndProviderId(provider, providerId).map(LoginKey::member).map(MemberView::from)
                .orElseGet(() -> {
                    Member member = members.save(new Member(name, Grade.BASIC));
                    keys.save(LoginKey.social(member, provider, providerId));
                    return MemberView.from(member);
                });
    }

    public Optional<LoginKey> passwordKey(String loginId) {
        return keys.findByProviderAndProviderId(Provider.LOCAL, loginId);
    }

    public MemberView member(Long id) {
        return members.findById(id).map(MemberView::from).orElseThrow(() -> new NotFoundException("회원 없음: " + id));
    }
}
