package capstone.auth;

import jakarta.servlet.http.HttpSession;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.*;

/** 인가 서버에 로그인해 둔 브라우저. 기기를 끊을 때 이것도 끊지 않으면, 비밀번호 없이 새 로그인이 생겨요. */
@Component
class Browsers {
    private final Map<String, HttpSession> open = new ConcurrentHashMap<>();
    private final boolean keep;
    /** 켜 두면 고치기 전의 모습이에요. 시험에서만 써요. */
    Browsers(@Value("${ride.keep-browser:false}") boolean keep) { this.keep = keep; }

    // #region browser
    /** 코드를 내줄 때의 브라우저 세션을 로그인 번호와 묶어요. */
    void remember(String sid) {
        if (RequestContextHolder.getRequestAttributes()
                instanceof ServletRequestAttributes q) {
            var s = q.getRequest().getSession(false);       // 토큰 요청에는 없어요
            if (s != null) open.putIfAbsent(sid, s);
        }
    }
    void end(String sid) {
        var s = open.remove(sid);
        if (s == null || keep) return;
        try { s.invalidate(); } catch (IllegalStateException e) { /* 이미 끝남 */ }
    }
    // #endregion
}
