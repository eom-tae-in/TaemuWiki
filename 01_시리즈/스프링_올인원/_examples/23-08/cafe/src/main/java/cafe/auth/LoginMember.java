package cafe.auth;

import cafe.member.Role;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;

/** 세션에 들어가는 신분증. 비밀번호로 왔든 카카오로 왔든 모양이 같아요. */
public class LoginMember implements UserDetails, OAuth2User, CredentialsContainer {
    private final Long id;
    private final Role role;
    private String password;

    public LoginMember(Long id, Role role, String password) {
        this.id = id;
        this.role = role;
        this.password = password;
    }

    public Long id() { return id; }

    @Override
    public String getUsername() { return id.toString(); }

    @Override
    public String getName() { return id.toString(); }

    @Override
    public String getPassword() { return password; }

    @Override
    public void eraseCredentials() { password = null; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public Map<String, Object> getAttributes() { return Map.of(); }
}
