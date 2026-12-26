package ch45;

import static kit.Kit.*;
import static ride.Trip.random;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntFunction;
import ride.Families;

/** H05: 화면 다섯 개가 동시에 401을 받아요. 각자 갱신할 때와 한 번만 갱신할 때를 견줘요. */
public class OneRefresh {
    /** 갱신을 맡는 서버. 규칙은 Families와 같고, 고장도 흉내 내요. */
    static final class Server {
        final Connection db = h2("ch45" + random()); final AtomicInteger asked = new AtomicInteger(); volatile String mode = ""; volatile String access = "a0"; String first;
        Server() { Families.create(db); first = Families.open(db, "phone", "u1", "phone", 90); }
        synchronized String[] renew(String old) throws Exception {
            asked.incrementAndGet(); if (mode.equals("멈춤")) Thread.sleep(400); if (mode.equals("고장")) throw new IllegalStateException("503");
            String next = random(); if (!Families.rotate(db, old, next).equals("바꿈")) throw new IllegalStateException("invalid_grant");
            access = "a" + asked.get(); return new String[]{access, next};
        }
        boolean api(String token) { return token.equals(access) && !token.equals("a0"); }      // a0은 막 끝난 토큰
    }

    /** 화면마다 알아서 갱신해요. */
    static final class Each {
        final Server s; volatile String access = "a0", refresh; Each(Server s) { this.s = s; refresh = s.first; }
        String call() { if (s.api(access)) return "됨"; String mine = refresh; try { nap(20); String[] g = s.renew(mine); access = g[0]; refresh = g[1]; return s.api(g[0]) ? "됨" : "다시 로그인"; } catch (Exception e) { return "다시 로그인"; } }
    }

    // #region shared
    /** 갱신은 한 번만 가고, 화면들은 그 결과를 나눠 가져요. */
    static final class Shared {
        private final Server server;
        private volatile String access = "a0", refresh;
        private CompletableFuture<String> going;           // 지금 가는 중인 갱신
        private long quietUntil = System.nanoTime();       // 고장이면 잠깐 쉬어요
        Shared(Server s) { server = s; refresh = s.first; }

        String call() {
            String seen = access;
            if (server.api(seen)) return "됨";
            try {
                String fresh = renew(seen).get(200, TimeUnit.MILLISECONDS);
                return server.api(fresh) ? "됨" : "다시 로그인";  // 다시는 한 번만
            } catch (TimeoutException e) { return "잠시 뒤 다시"; }
            catch (Exception e) {
                return e.getCause().getMessage().equals("503")
                        ? "잠시 뒤 다시" : "다시 로그인";
            }
        }
        private synchronized CompletableFuture<String> renew(String seen) {
            if (!access.equals(seen))                      // 누가 벌써 바꿨어요
                return CompletableFuture.completedFuture(access);
            if (going != null) return going;               // 가는 중이면 함께 기다려요
            if (System.nanoTime() - quietUntil < 0)
                return CompletableFuture.failedFuture(
                        new IllegalStateException("503"));
            CompletableFuture<String> mine = CompletableFuture.supplyAsync(() -> {
                try {
                    String[] got = server.renew(refresh);
                    refresh = got[1]; access = got[0]; return got[0];
                } catch (Exception e) { throw new CompletionException(e); }
            });
            going = mine;                                  // 끝나면 자리를 비워요
            mine.whenComplete((v, e) -> { synchronized (this) {
                going = null;
                if (e != null) quietUntil = System.nanoTime() + 1_000_000_000L;
            } });
            return mine;
        }
    }
    // #endregion

    static Object[] five(String name, Server s, Callable<String> screen) throws Exception {
        var pool = Executors.newFixedThreadPool(5); var gate = new CyclicBarrier(5); var all = new ArrayList<Future<String>>(); long at = System.nanoTime();
        for (int i = 0; i < 5; i++) all.add(pool.submit(() -> { gate.await(); return screen.call(); })); var got = new TreeMap<String, Integer>(); for (var f : all) got.merge(f.get(2, TimeUnit.SECONDS), 1, Integer::sum);
        pool.shutdown(); nap(450); return new Object[]{name, s.asked.get() + "번", String.join(", ", got.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).toList()), Families.live(s.db, "phone") + "개"};
    }
    public static void main(String[] args) throws Exception {
        int[] w = {30, 12, 26, 14}; row(w, "화면 다섯이 함께 401을 받음", "갱신 요청", "화면이 받은 것", "살아 있는 줄");
        var s1 = new Server(); var each = new Each(s1); row(w, five("저마다 갱신", s1, each::call));
        for (String mode : new String[]{"", "고장", "멈춤"}) { var s = new Server(); s.mode = mode; var one = new Shared(s); row(w, five("한 번만 갱신" + (mode.isEmpty() ? "" : ", 서버 " + mode), s, one::call)); }
    }
}
