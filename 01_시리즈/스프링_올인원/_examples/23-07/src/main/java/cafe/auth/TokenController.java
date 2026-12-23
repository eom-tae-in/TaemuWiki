package cafe.auth;

import cafe.member.MemberService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인한 사람(세션)에게 10분짜리 출입증(JWT)을 줘요. */
@RestController
public class TokenController {
    private final MemberService members;
    private final TokenIssuer issuer;

    public TokenController(MemberService members, TokenIssuer issuer) {
        this.members = members;
        this.issuer = issuer;
    }

    @PostMapping("/auth/token")
    public TokenIssuer.Token token(@AuthenticationPrincipal LoginMember login) {
        return issuer.issue(members.member(login.id()));                  // 역할은 지금 것을 다시 읽어요
    }
}
