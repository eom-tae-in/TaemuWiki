package capstone.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.web.authentication.AuthenticationConverter;

/**
 * 공개 클라이언트(모바일 앱)의 갱신과 토큰 거두기 요청을 받아요. 스프링의 처음 동작에는 없는 길이에요.
 * 비밀값이 없으니 앱을 증명하지 못해요. 그래서 갱신 토큰을 한 번만 쓰게 하는 것이 꼭 필요해요.
 */
final class MobileRefresh {
    private MobileRefresh() { }

    // #region converter
    static class Converter implements AuthenticationConverter {
        @Override public Authentication convert(HttpServletRequest q) {
            boolean ours = "refresh_token".equals(q.getParameter("grant_type"))
                    || q.getRequestURI().equals("/oauth2/revoke");      // 앱의 로그아웃
            boolean noSecret = q.getHeader("Authorization") == null
                    && q.getParameter("client_secret") == null;
            String id = q.getParameter("client_id");
            return ours && noSecret && id != null
                    ? new OAuth2ClientAuthenticationToken(id,
                            ClientAuthenticationMethod.NONE, null, null) : null;
        }
    }
    // #endregion
    record Provider(RegisteredClientRepository clients) implements AuthenticationProvider {
        // #region provider
        @Override public Authentication authenticate(Authentication a) {
            var ask = (OAuth2ClientAuthenticationToken) a;
            boolean mine = ask.getAdditionalParameters().isEmpty()
                    && ClientAuthenticationMethod.NONE
                            .equals(ask.getClientAuthenticationMethod());
            if (!mine) return null;                       // 다른 길이 맡아요
            var app = clients.findByClientId(ask.getPrincipal().toString());
            if (app == null || !app.getClientAuthenticationMethods()
                    .equals(java.util.Set.of(ClientAuthenticationMethod.NONE)))
                throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_CLIENT);
            return new OAuth2ClientAuthenticationToken(app,
                    ClientAuthenticationMethod.NONE, null);
        }
        // #endregion
        @Override public boolean supports(Class<?> type) { return OAuth2ClientAuthenticationToken.class.isAssignableFrom(type); }
    }
}
