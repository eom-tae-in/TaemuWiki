package ch21;

import static kit.Kit.*;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;
import org.springframework.security.core.context.SecurityContextHolder;

/** 지금 누구인지는 스레드에 붙어 있어요. 다른 스레드에 일을 맡기면 어떻게 되나요? */
public class OtherThread {
    static String who() { var a = SecurityContextHolder.getContext().getAuthentication(); return a == null ? "모름" : a.getName(); }

    /** 요청 하나를 흉내 내요. 들어올 때 채우고, 나갈 때 비워요. */
    // #region request
    static String request(String name, Callable<String> work) throws Exception {
        var box = SecurityContextHolder.createEmptyContext();       // 늘 새 상자
        box.setAuthentication(UsernamePasswordAuthenticationToken
                .authenticated(name, null, java.util.List.of()));
        SecurityContextHolder.setContext(box);
        try { return work.call(); }
        finally { SecurityContextHolder.clearContext(); }           // 꼭 비워요
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        int[] w = {48, 12, 12};
        row(w, "일을 맡긴 곳", "u1의 요청", "u2의 요청");
        row(w, "같은 스레드", request("u1", OtherThread::who), request("u2", OtherThread::who));
        try (var pool = Executors.newFixedThreadPool(1)) { row(w, "보통 스레드 풀", request("u1", () -> pool.submit(OtherThread::who).get()), request("u2", () -> pool.submit(OtherThread::who).get())); }
        // #region delegate
        try (ExecutorService plain = Executors.newFixedThreadPool(1)) {
            // 맡기는 순간의 상자를 함께 보내고, 끝나면 치워요
            var pool = new DelegatingSecurityContextExecutorService(plain);
            row(w, "상자를 함께 보내는 풀",
                    request("u1", () -> pool.submit(OtherThread::who).get()),
                    request("u2", () -> pool.submit(OtherThread::who).get()));
        }
        // #endregion
        // #region inherit
        SecurityContextHolder.setStrategyName(
                SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);
        try (var pool = Executors.newFixedThreadPool(1)) {
            row(w, "새 스레드가 물려받게 한 설정 + 스레드 풀",
                    request("u1", () -> pool.submit(OtherThread::who).get()),
                    request("u2", () -> pool.submit(OtherThread::who).get()));
        }
        // #endregion
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_THREADLOCAL);
        say(""); String after = request("u1", OtherThread::who) + " → " + who(); say("요청이 끝난 뒤 같은 스레드: %s", after);
    }
}
