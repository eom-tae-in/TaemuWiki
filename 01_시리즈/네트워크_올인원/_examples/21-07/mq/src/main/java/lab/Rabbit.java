package lab;

import com.rabbitmq.client.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.*;

/** RabbitMQ의 줄(queue)에 넣고 꺼내요.
 *    make                       줄 둘을 만들어요: orders와, 실패한 것이 가는 orders.dead
 *    send 개수 [느린일]          주문을 넣어요. 넣을 때마다 브로커의 확인을 기다려요
 *    call 개수                  견줘 보기: 줄 대신 일하는 서버를 HTTP로 직접 불러요
 *    work 이름 [auto|ack] [ms]  꺼내서 일해요. auto는 받자마자 지우고, ack는 일을 마친 뒤 지워요
 *    poison [nack|reject]       'bad'라는 주문에서 늘 실패해요
 *    size                       줄에 남은 수 */
public class Rabbit {
    static final String Q = "orders", DEAD = "orders.dead";
    static final long start = System.nanoTime();
    static void say(String f, Object... a) { System.out.printf("%5.1f초  " + f + "%n", merge((System.nanoTime() - start) / 1e9, a)); }
    static Object[] merge(Object first, Object[] rest) { var l = new ArrayList<Object>(List.of(first)); l.addAll(Arrays.asList(rest)); return l.toArray(); }

    public static void main(String[] a) throws Exception {
        if (a[0].equals("call")) { call(Integer.parseInt(a[1])); return; }
        var f = new ConnectionFactory(); f.setHost("mq.example.com");
        var link = f.newConnection(); var ch = link.createChannel();
        switch (a[0]) {
            case "make" -> {
                for (String q : List.of(Q, DEAD)) ch.queueDelete(q);
                ch.queueDeclare(DEAD, true, false, false, Map.of("x-queue-type", "quorum"));
                ch.queueDeclare(Q, true, false, false, Map.of("x-queue-type", "quorum", "x-delivery-limit", 3,
                    "x-dead-letter-exchange", "", "x-dead-letter-routing-key", DEAD));
            }
            case "send" -> {
                ch.confirmSelect();
                String[] body = a.length > 2 ? a[2].split(",") : new String[0];
                int n = Integer.parseInt(a[1]); long t = System.nanoTime();
                for (int i = 1; i <= n; i++) {
                    String m = i <= body.length ? body[i - 1] : "주문 " + i;
                    ch.basicPublish("", Q, new AMQP.BasicProperties.Builder().messageId("o-" + i).deliveryMode(2).build(), m.getBytes("UTF-8"));
                    ch.waitForConfirmsOrDie(5000);
                }
                System.out.printf("%d건을 줄에 넣음, 한 건에 %.0fms%n", n, (System.nanoTime() - t) / 1e6 / n);
            }
            case "work" -> {
                String me = a[1]; boolean auto = a.length > 2 && a[2].equals("auto"); int ms = a.length > 3 ? Integer.parseInt(a[3]) : 100;
                if (!auto) ch.basicQos(1);                                       // 한 번에 하나만 맡아요
                var done = new AtomicInteger(); var last = new AtomicLong(System.nanoTime());
                ch.basicConsume(Q, auto, (tag, d) -> {
                    String m = new String(d.getBody(), "UTF-8");
                    if (ms >= 1000) say("%s: %s 시작%s", me, m, d.getEnvelope().isRedeliver() ? " (다시 온 것)" : "");
                    try { Thread.sleep(ms); } catch (InterruptedException e) { return; }
                    if (!auto) ch.basicAck(d.getEnvelope().getDeliveryTag(), false);
                    if (ms >= 1000) say("%s: %s 끝", me, m);
                    done.incrementAndGet(); last.set(System.nanoTime());
                }, tag -> { });
                while (System.nanoTime() - last.get() < (ms + 1500) * 1_000_000L) Thread.sleep(50);
                System.out.printf("%s: %d건 처리%n", me, done.get());
            }
            case "poison" -> {
                boolean nack = a[1].equals("nack"); ch.basicQos(1); var tries = new AtomicInteger();
                ch.basicConsume(Q, false, (tag, d) -> {
                    String m = new String(d.getBody(), "UTF-8"); long t = d.getEnvelope().getDeliveryTag();
                    if (!m.equals("bad")) { ch.basicAck(t, false); say("%s 끝", m); return; }
                    if (tries.incrementAndGet() <= 5) say("bad 실패 %d번째", tries.get());
                    if (nack) ch.basicNack(t, false, true); else ch.basicReject(t, true);
                }, tag -> { });
                Thread.sleep(3000); System.out.printf("3초 동안 bad를 %,d번 받음%n", tries.get());
            }
            case "size" -> System.out.printf("%s에 %d건, %s에 %d건%n", Q, ch.messageCount(Q), DEAD, ch.messageCount(DEAD));
        }
        link.close();
    }

    static void call(int n) throws Exception {
        var http = HttpClient.newHttpClient(); long t = System.nanoTime(); int bad = 0;
        for (int i = 0; i < n; i++)
            try { if (http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/work")).timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.ofString()).statusCode() != 200) bad++; }
            catch (IOException e) { bad++; }
        System.out.printf("%d건을 직접 부름, 한 건에 %.0fms, 실패 %d건%n", n, (System.nanoTime() - t) / 1e6 / n, bad);
    }
}
