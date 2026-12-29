package ch49;

import static lab.Lab.*;

import java.sql.*;

/** 중간 풀(PgBouncer, 거래마다 빌려줌) 뒤에서는 연결에 적어 둔 것이 다른 손님에게 가요. DB로 가는 연결을 하나만 두고 봐요. */
public class Borrowed {
    public static void main(String[] a) throws Exception {
        var url = System.getenv("BOUNCER_URL");
        try (var kim = DriverManager.getConnection(url); var lee = DriverManager.getConnection(url)) {
            say("[연결에 적기]");
            // #region session
            script(kim, "SET app.tenant = 'A'");                          // 김: 이 연결은 A지역이에요
            var seen = one(lee, "SELECT current_setting('app.tenant', true)");   // 이: 아무것도 안 적었어요
            // #endregion
            say("  이가 읽은 지역: %s", seen);
            script(lee, "RESET app.tenant");

            say("[거래 안에만 적기]");
            // #region local
            kim.setAutoCommit(false);
            script(kim, "SET LOCAL app.tenant = 'A'");                    // 거래가 끝나면 지워져요
            var mine = one(kim, "SELECT current_setting('app.tenant', true)");
            kim.commit(); kim.setAutoCommit(true);
            seen = one(lee, "SELECT current_setting('app.tenant', true)");
            // #endregion
            say("  김이 읽은 지역: %s, 이가 읽은 지역: '%s'", mine, seen);

            say("[연결에 거는 잠금]");
            // #region lock
            boolean k = one(kim, "SELECT pg_try_advisory_lock(7)");       // 정산은 한 명만
            boolean l = one(lee, "SELECT pg_try_advisory_lock(7)");
            // #endregion
            say("  김이 얻음: %s, 이가 얻음: %s", k, l);
            say("[두 손님이 쓰는 DB 연결] 김 %s, 이 %s", one(kim, "SELECT pg_backend_pid()") + "번", one(lee, "SELECT pg_backend_pid()") + "번");
        }
    }
}
