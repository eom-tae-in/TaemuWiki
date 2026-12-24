package moduta;

import static moduta.Db.*;

/** 일이 유효기간(0.5초)보다 길면? 기한을 계속 미루면? 미루던 프로세스가 통째로 멈추면? */
class ShortLease {
    public static void main(String[] args) throws Exception {
        try (var x = new RedisLock()) {
            System.out.println("[Redis 8, 유효기간 0.5초, 일은 1.2초]");
            for (String how : new String[]{"plain", "renew", "freeze"}) {
                x.redis.del("lock:J1");
                try (var a = new Child(Holder.class, "A", how.equals("plain") ? "plain" : "renew")) {
                    a.hear("잡음"); if (how.equals("freeze")) a.freeze();
                    Thread.sleep(800); boolean b = x.take("lock:J1", "B", 60_000);
                    if (how.equals("freeze")) a.thaw();
                    String end = a.hear("끝");
                    say("%s: 0.8초 뒤 B가 잡기 %s, A는 %s", switch (how) { case "plain" -> "미루지 않음"; case "renew" -> "0.15초마다 미룸"; default -> "미루다가 프로세스가 0.8초 멈춤"; }, b ? "성공(둘이 함께 일함)" : "실패", end);
                    must(b == !how.equals("renew"), "예상과 달라요");
                }
            }
        }
    }
}
