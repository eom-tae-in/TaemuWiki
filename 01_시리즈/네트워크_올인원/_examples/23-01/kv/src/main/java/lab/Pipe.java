package lab;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import redis.clients.jedis.*;
import redis.clients.jedis.exceptions.JedisDataException;

/** 여러 명령을 이어 보내기.  kv Pipe speed | mixed | half | lua | unread */
class Pipe {
    static final String HOST = "10.0.20.30";
    static long[] segs() throws Exception {                      // 이 컴퓨터가 지금까지 받고 보낸 TCP 조각의 수
        var l = Files.readAllLines(Path.of("/proc/net/snmp")).stream().filter(s -> s.startsWith("Tcp:")).toList().get(1).split(" ");
        return new long[]{Long.parseLong(l[10]), Long.parseLong(l[11])};
    }
    static void show(String name, Callable<?> c) throws Exception {
        var a = segs(); long t = System.nanoTime(); c.call(); double ms = (System.nanoTime() - t) / 1e6; Thread.sleep(50); var b = segs();
        System.out.printf("%-14s %6.0fms   보낸 조각 %5d   받은 조각 %5d%n", name, ms, b[1] - a[1], b[0] - a[0]);
    }
    static Object pipe(Jedis j, int n, int each) {
        for (int i = 0; i < n; i += each) { var p = j.pipelined(); for (int k = 0; k < each; k++) p.incr("n"); p.sync(); } return 0; }

    public static void main(String[] a) throws Exception {
        try (var j = new Jedis(HOST, 6379); var other = new Jedis(HOST, 6379)) {
            switch (a[0]) {
                case "speed" -> {                                // INCR 2,000번
                    for (int i = 0; i < 20; i++) pipe(j, 2000, 100);
                    show("하나씩", () -> { for (int i = 0; i < 2000; i++) j.incr("n"); return 0; });
                    for (int each : new int[]{10, 100, 2000}) show(each + "개씩 묶어", () -> pipe(j, 2000, each));
                    show("MSET 한 번", () -> { var kv = new String[4000]; for (int i = 0; i < 4000; i++) kv[i] = "k" + i / 2; return j.mset(kv); });
                }
                case "mixed" -> {                                // 가운데 하나가 틀리면
                    j.set("이름", "mina"); var p = j.pipelined(); p.set("a", "1"); p.incr("이름"); p.set("b", "2");
                    for (Object r : p.syncAndReturnAll()) System.out.println(r instanceof JedisDataException e ? "오류 " + e.getMessage() : r);
                    System.out.println("a=" + j.get("a") + " b=" + j.get("b"));
                }
                case "half" -> {                                 // 묶어 보낸 20,000번 사이에 다른 손님이 끼어드나
                    j.set("n", "0"); j.del("본 값"); var t = Thread.ofPlatform().start(() -> { var seen = new TreeSet<Long>(); long v; do { v = Long.parseLong(other.get("n")); seen.add(v); } while (v < 20000); System.out.println("묶음 도중 다른 손님이 본 값 " + seen); });
                    Thread.sleep(20); pipe(j, 20000, 20000); t.join();
                    j.set("n", "0"); t = Thread.ofPlatform().start(() -> { var seen = new TreeSet<Long>(); long v; do { v = Long.parseLong(other.get("n")); seen.add(v); } while (v < 20000); System.out.println("MULTI 도중 다른 손님이 본 값 " + seen); });
                    Thread.sleep(20); var m = j.multi(); for (int i = 0; i < 20000; i++) m.incr("n"); m.exec(); t.join();
                }
                case "unread" -> {                               // 답을 안 읽으면 답은 어디에 쌓이나
                    j.set("page", "x".repeat(10_000)); j.clientSetname("lazy"); var p = j.pipelined(); for (int i = 0; i < 10_000; i++) p.get("page");
                    Thread.sleep(1000); for (String c : other.clientList().split("\n")) if (c.contains("lazy") || c.contains("omem") && !c.contains("omem=0")) System.out.println(c.replaceAll(".*(omem=\\d+).*", "답을 안 읽은 손님 $1바이트"));
                    p.sync(); Thread.sleep(300); for (String c : other.clientList().split("\n")) if (c.contains("id=" )) System.out.println(c.replaceAll(".*(name=\\S*).*(omem=\\d+).*", "읽은 뒤 $1 $2"));
                }
            }
        }
    }
}
