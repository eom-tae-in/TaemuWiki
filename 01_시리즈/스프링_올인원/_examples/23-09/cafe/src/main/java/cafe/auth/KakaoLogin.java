package cafe.auth;

import cafe.member.MemberService;
import cafe.member.MemberView;
import cafe.member.Provider;
import java.util.Map;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

/** 카카오가 알려 준 회원번호로 우리 회원을 찾아요. 처음 왔으면 만들어요. */
@Component
public class KakaoLogin extends DefaultOAuth2UserService {
    private final MemberService members;

    public KakaoLogin(MemberService members) {
        this.members = members;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) {
        OAuth2User kakao = super.loadUser(request);                       // 카카오에 물어봐요 (/v2/user/me)
        MemberView member = members.findOrJoin(Provider.KAKAO, kakao.getName(), nickname(kakao));
        return new LoginMember(member.id(), member.role(), null);
    }

    /** 손님이 별명 제공에 동의하지 않으면 아예 안 와요. */
    private static String nickname(OAuth2User kakao) {
        return kakao.getAttribute("kakao_account") instanceof Map<?, ?> account
                && account.get("profile") instanceof Map<?, ?> profile
                && profile.get("nickname") instanceof String nickname ? nickname : "카카오 손님";
    }
}
