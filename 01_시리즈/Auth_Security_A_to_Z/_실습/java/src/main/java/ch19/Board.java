package ch19;

import java.util.UUID;
import kit.Boot;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;

/** 후기 게시판. 같은 후기를 여러 방법으로 화면에 그려요. browser/19-xss가 불러요. */
@Boot @RestController
public class Board {
    static volatile String mail = "u1@home.test";
    @Bean UserDetailsService people(Environment env) { return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + env.getProperty("lab.password", UUID.randomUUID().toString())).build()); }
    @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).formLogin(Customizer.withDefaults()).build(); }

    @GetMapping(path = "/board", produces = "text/html;charset=UTF-8")
    String board(@RequestParam String how, @RequestParam String text, @RequestParam(defaultValue = "") String csp, CsrfToken csrf, jakarta.servlet.http.HttpServletResponse res) {
        String nonce = UUID.randomUUID().toString();
        if (csp.equals("nonce")) res.setHeader("Content-Security-Policy", policy(nonce));
        if (csp.equals("inline")) res.setHeader("Content-Security-Policy", "script-src 'self' 'unsafe-inline'");
        String ours = "<script nonce='" + nonce + "'>localStorage.setItem('at','TOKEN-CANARY')</script><meta name=_csrf content='" + csrf.getToken() + "'>";
        return "<!doctype html><title>후기</title>" + ours + switch (how) {
            // #region render
            case "raw"    -> "<p>" + text + "</p>";                       // 그대로 이어 붙임
            case "html"   -> "<p>" + HtmlUtils.htmlEscape(text) + "</p>";  // 글자로 바꿈
            case "href"   -> "<a id=a href=\"" + HtmlUtils.htmlEscape(text)
                                 + "\">누리집</a>";                       // 주소 자리
            // #endregion
            case "dom"    -> "<p id=p></p><template id=t>" + HtmlUtils.htmlEscape(text) + "</template><script nonce='" + nonce + "'>p.innerHTML=t.content.textContent</script>";
            case "text"   -> "<p id=p></p><template id=t>" + HtmlUtils.htmlEscape(text) + "</template><script nonce='" + nonce + "'>p.textContent=t.content.textContent</script>";
            default -> "";
        };
    }
    // #region csp
    /** 이번 답에서만 쓰는 번호표(nonce)가 붙은 스크립트만 돌려요. */
    static String policy(String nonce) {
        return "default-src 'self'; script-src 'nonce-" + nonce + "'; "
                + "object-src 'none'; base-uri 'none'; frame-ancestors 'none'";
    }
    // #endregion
    @PostMapping("/mail") String mail(@RequestParam String to) { mail = to; return "ok"; }
    @GetMapping("/mail") String mail() { return mail; }
}
