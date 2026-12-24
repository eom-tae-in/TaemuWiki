package moduta;

import static moduta.Db.*;

/** 늦게 끝난 A가 락을 놓을 때 무슨 일이 생길까요? */
class WrongRelease {
    static final String L = "lock:J1";
    public static void main(String[] args) throws Exception {
        try (var x = new RedisLock()) {
            System.out.println("[Redis 8, Redis가 한 대]");
            late(x); long n = x.redis.del(L);
            say("그냥 지우면: %d개 지움, 주인 %s, C가 잡기 %s", n, x.owner(L), x.take(L, "C", 60_000) ? "성공" : "실패"); must(n == 1, "B의 락이 지워져요");
            x.redis.del(L); x.take(L, "A", 150); String seen = x.owner(L); Thread.sleep(250); x.take(L, "B", 60_000);
            if (seen.equals("A")) n = x.redis.del(L);
            say("읽어서 확인하고 따로 지우면: 확인할 때 주인 %s, %d개 지움, 주인 %s", seen, n, x.owner(L)); must(x.owner(L).equals("없음"), "그 사이에 바뀌어요");
            late(x); boolean freed = x.free(L, "A");
            say("확인과 삭제를 한 번에 하면: %d개 지움, 주인 %s, C가 잡기 %s", freed ? 1 : 0, x.owner(L), x.take(L, "C", 60_000) ? "성공" : "실패"); must(!freed && x.owner(L).equals("B"), "B의 락이 남아요");
            say("Redis 8.4의 한 줄 명령으로도: DELEX %s IFEQ A, %s개 지움", L, delex(x)); must(x.owner(L).equals("B"), "남아요");
        }
    }
    /** A가 150밀리초짜리 락을 잡고 늦었고, 그 사이 B가 잡았어요. */
    static void late(RedisLock x) throws Exception { x.redis.del(L); x.take(L, "A", 150); Thread.sleep(250); must(x.take(L, "B", 60_000), "B가 잡아야 해요"); }
    static Object delex(RedisLock x) { return x.redis.eval("return redis.call('DELEX', KEYS[1], 'IFEQ', ARGV[1])", io.lettuce.core.ScriptOutputType.INTEGER, new String[]{L}, "A"); }
}
