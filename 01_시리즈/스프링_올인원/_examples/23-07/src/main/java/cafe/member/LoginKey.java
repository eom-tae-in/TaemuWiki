package cafe.member;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** 회원이 가진 열쇠. 한 사람이 비밀번호와 카카오를 함께 가질 수 있어요. */
@Entity
public class LoginKey {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;
    @Enumerated(EnumType.STRING)
    private Provider provider;
    private String providerId;
    private String password;

    protected LoginKey() {
    }

    private LoginKey(Member member, Provider provider, String providerId, String password) {
        this.member = member;
        this.provider = provider;
        this.providerId = providerId;
        this.password = password;
    }

    public static LoginKey password(Member member, String loginId, String encodedPassword) {
        return new LoginKey(member, Provider.LOCAL, loginId, encodedPassword);
    }

    public static LoginKey social(Member member, Provider provider, String providerId) {
        return new LoginKey(member, provider, providerId, null);
    }

    public Member member() { return member; }

    public String password() { return password; }
}
