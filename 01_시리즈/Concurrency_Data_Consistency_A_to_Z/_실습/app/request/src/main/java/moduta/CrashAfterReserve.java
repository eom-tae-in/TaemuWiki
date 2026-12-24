package moduta;

import static moduta.Each.*;

import java.io.*;
import java.net.URI;
import java.net.http.*;

/** 승인하기 직전에 서버 프로세스를 진짜로 죽여요. 남은 서버가 같은 요청을 이어받을 수 있을까요? */
class CrashAfterReserve {
    /** 죽을 서버. 승인을 시도하려는 순간 프로세스가 끝나요. */
    static class Doomed {
        public static void main(String[] args) throws Exception {
            var s = new Service(args[0], "conditional", "--moduta.flow=" + args[1]);
            Service.Hooks.beforeAttempt = c -> Runtime.getRuntime().halt(1);
            System.out.println(s.url);
        }
    }
    public static void main(String[] args) throws Exception {
        Each.flow(s -> {
            var process = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Dmoduta.sql=" + System.getProperty("moduta.sql"),
                    "-cp", System.getProperty("java.class.path"), "moduta.CrashAfterReserve$Doomed", s.db, s.flow).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            String url = new BufferedReader(new InputStreamReader(process.getInputStream())).readLine();
            String seen;
            try {
                seen = "" + s.http.send(HttpRequest.newBuilder(URI.create(url + "/tenants/A/approvals")).header("Content-Type", "application/json").header("X-Rider", "U1").header("Idempotency-Key", "k1")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"B17\"}")).build(), HttpResponse.BodyHandlers.ofString()).statusCode();
            } catch (IOException e) { seen = "연결이 끊김"; }
            say("죽은 서버에 보낸 요청: %s, 프로세스 종료 코드 %d", seen, process.waitFor());
            say("  결과 조회: %s, 자전거 %s", s.find("A", "U1", "k1"), s.bike("A", "B17"));
            long t = System.nanoTime();
            var again = s.post("A", "U1", "k1", "B17", java.time.Duration.ofMillis(1000));
            say("  다른 서버로 다시: %s", again);
            if (again.status() == 201) return;
            while (again.status() != 201) again = s.post("A", "U1", "k1", "B17");
            say("  계속 다시 보내니 : %s, 첫 재전송부터 %.0f초쯤 뒤", again, (System.nanoTime() - t) / 1e9);
            say("  몇 번째 시도인가 : %d, 승인 %d건", s.jdbc.sql("SELECT attempt_no FROM command_record").query(Integer.class).single(), s.approvals());
        });
    }
}
