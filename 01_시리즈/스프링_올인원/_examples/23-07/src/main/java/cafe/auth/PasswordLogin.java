package cafe.auth;

import cafe.member.MemberService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/** 아이디로 회원을 찾아 줘요. 비밀번호가 맞는지는 스프링 시큐리티가 확인해요. */
@Component
public class PasswordLogin implements UserDetailsService {
    private final MemberService members;

    public PasswordLogin(MemberService members) {
        this.members = members;
    }

    @Override
    public UserDetails loadUserByUsername(String loginId) {
        return members.passwordKey(loginId)
                .map(key -> new LoginMember(key.member().id(), key.member().role(), key.password()))
                .orElseThrow(() -> new UsernameNotFoundException("없는 아이디"));
    }
}
