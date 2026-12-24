package ch22;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import lab.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 0.3초마다 기한을 미루는 A를 프로세스째로 얼려요. 깨어난 A는 무엇을 하나요? */
public class Frozen {
    static final String LEASE = "lab05:{A:J1}:lease", RESULT = "lab05:{A:J1}:result";

    public static class Worker {
        public static void main(String[] a) throws Exception {
            var client = RedisClient.create(RedisURI.create("127.0.0.1", Integer.parseInt(a[0])));
            var redis = client.connect().sync(); var lease = new Lease(redis, LEASE);
            check(lease.take("owner-A", 1000), "A가 잡아요");
            // #region watchdog
            var daemon = Thread.ofPlatform().daemon().factory();
            var dog = Executors.newSingleThreadScheduledExecutor(daemon);
            dog.scheduleAtFixedRate(() -> lease.renew("owner-A", 1000),
                    300, 300, TimeUnit.MILLISECONDS);
            // #endregion
            System.out.println("잡음"); System.out.flush();
            new BufferedReader(new InputStreamReader(System.in)).readLine();       // 일이 끝나기를 기다려요
            redis.set(RESULT, "A의 결과");                                          // 아직 내 차례인 줄 알아요
            System.out.println("썼음 " + lease.renew("owner-A", 1000)); System.out.flush();
            Runtime.getRuntime().halt(0);
        }
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd(); var lease = new Lease(redis, LEASE);
            Process a = child(Worker.class, lab.port);
            var said = new BufferedReader(new InputStreamReader(a.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
            check("잡음", said.readLine(), "A가 시작했어요");
            pause(2000);
            say("2초 뒤: 주인 %s, B가 잡으면 %s   (기한 1초를 계속 미루고 있어요)", redis.get(LEASE), lease.take("owner-B", 30_000));

            sh("kill", "-STOP", "" + a.pid());                       // A의 프로세스가 통째로 멈춰요
            pause(1300);
            say("A가 1.3초 멈춘 뒤: 주인 %s, B가 잡으면 %s", redis.get(LEASE), lease.take("owner-B", 30_000));
            redis.set(RESULT, "B의 결과");
            say("B가 저장: %s", redis.get(RESULT));

            a.outputWriter().write("끝\n"); a.outputWriter().flush();
            sh("kill", "-CONT", "" + a.pid());                       // 다시 움직여요
            String after = said.readLine(); a.waitFor();
            say("깨어난 A: 저장한 뒤에야 기한을 미루려 했더니 %s", after.substring(3));
            say("남은 결과: %s, 임대의 주인: %s", redis.get(RESULT), redis.get(LEASE));
            check("A의 결과", redis.get(RESULT), "옛 작업자가 덮었어요");
        }
    }
}
