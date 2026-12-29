import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 인기 있는 칸 하나가 만료된 순간 300명이 몰려요. 그리고 칸 2,000개가 한꺼번에 만료되는 경우도 봐요. */
public class Stampede {
    static final AtomicInteger db = new AtomicInteger(), now = new AtomicInteger(), peak = new AtomicInteger();
    /** 50ms 걸리는 원본 조회. 동시에 몇 개가 도는지 세요 */
    static String origin() throws InterruptedException {
        db.incrementAndGet(); peak.accumulateAndGet(now.incrementAndGet(), Math::max);
        try { Thread.sleep(50); return "2"; } finally { now.decrementAndGet(); }
    }
    static final int APPS = 4;
    static List<ConcurrentHashMap<String, String>> memory;
    static List<ConcurrentHashMap<String, CompletableFuture<String>>> loading;

    static String naive(int app) throws Exception {
        String v = memory.get(app).get("map:A:0"); if (v != null) return v;
        v = origin(); memory.get(app).put("map:A:0", v); return v;
    }
    // region single
    /** 같은 칸을 읽으러 간 사람이 있으면 새로 가지 않고 그 결과를 함께 기다려요 */
    static String single(int app) throws Exception {
        String key = "map:A:0", v = memory.get(app).get(key); if (v != null) return v;
        CompletableFuture<String> mine = new CompletableFuture<>(), first = loading.get(app).putIfAbsent(key, mine);
        if (first != null) return first.get(2, TimeUnit.SECONDS);
        try { v = memory.get(app).get(key); if (v == null) v = origin();
              memory.get(app).put(key, v); mine.complete(v); return v; }
        catch (Exception e) { mine.completeExceptionally(e); throw e; }
        finally { loading.get(app).remove(key); }
    }
    // endregion
    interface Read { String get(int app) throws Exception; }
    static void crowd(String name, Read read) throws Exception {
        memory = new ArrayList<>(); loading = new ArrayList<>(); for (int i = 0; i < APPS; i++) { memory.add(new ConcurrentHashMap<>()); loading.add(new ConcurrentHashMap<>()); }
        db.set(0); peak.set(0); CountDownLatch go = new CountDownLatch(1);
        try (var users = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int u = 0; u < 300; u++) { int app = u % APPS; users.submit(() -> { go.await(); return read.get(app); }); }
            Thread.sleep(100); go.countDown();
        }
        System.out.printf("  %-26s 원본 조회 %3d번, 동시에 최대 %3d개%n", name, db.get(), peak.get());
    }
    /** 칸 2,000개를 같은 때 채웠을 때, 100ms마다 몇 칸이 만료되는지 */
    static void expiry(String name, int jitterMs) {
        Random r = new Random(1); int[] bucket = new int[60];
        for (int k = 0; k < 2_000; k++) bucket[(3_000 + r.nextInt(200) + (jitterMs == 0 ? 0 : r.nextInt(jitterMs))) / 100]++;     // 채우는 데 0.2초가 걸려요
        System.out.printf("  %-26s 가장 몰린 0.1초에 %,d칸 만료%n", name, Arrays.stream(bucket).max().orElse(0));
    }
    public static void main(String[] args) throws Exception {
        System.out.println("[인기 있는 칸 하나가 만료, 앱 4개에 300명]"); crowd("그냥 읽으면", Stampede::naive); crowd("한 사람만 가면(앱마다)", Stampede::single);
        System.out.println("[칸 2,000개의 만료 시각]"); expiry("모두 TTL 3초", 0); expiry("TTL 3초 + 무작위 0~2초", 2_000);
    }
}
