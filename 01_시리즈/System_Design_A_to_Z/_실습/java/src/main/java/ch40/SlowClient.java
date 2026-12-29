package ch40;

import static lab.Lab.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 한 명이 3초 동안 읽지 않아요. 나머지 49명이 얼마나 늦게 받는지, 느린 한 명의 몫이 얼마나 쌓이는지 봐요. */
public class SlowClient {
    static final int PHONES = 50, SIZE = 8_000;
    interface Way { void send(int phone, byte[] body) throws Exception; int pending(); }

    static String run(String name, java.util.function.Function<List<Socket>, Way> make) throws Exception {
        var pool = Executors.newCachedThreadPool(r -> { var t = new Thread(r); t.setDaemon(true); return t; }); var server = new ServerSocket(); server.setReceiveBufferSize(32_000); server.bind(new InetSocketAddress("127.0.0.1", 0));
        var ours = new ArrayList<Socket>(); var delay = Collections.synchronizedList(new ArrayList<Double>()); var slowLast = new AtomicLong(-1); var slowGot = new AtomicInteger(); var closed = new AtomicBoolean(); long[] sentAt = new long[100];
        for (int i = 0; i < PHONES; i++) {
            int me = i; var k = new Socket(); k.setReceiveBufferSize(32_000); k.connect(server.getLocalSocketAddress()); var mine = server.accept(); mine.setSendBufferSize(32_000); ours.add(mine);
            pool.submit(() -> { var in = new DataInputStream(k.getInputStream()); if (me == 0) Thread.sleep(3_000); try { while (true) { int n = in.readInt(); in.readFully(new byte[SIZE - 4]); if (me == 0) { slowLast.set(n); slowGot.incrementAndGet(); } else delay.add((System.nanoTime() - sentAt[n]) / 1e6); } } catch (IOException e) { if (me == 0) closed.set(true); } return null; });
        }
        var way = make.apply(ours); int most = 0; long t0 = System.nanoTime();
        for (int n = 0; n < 100; n++) {                                         // 50ms마다 한 번, 5초 동안
            long ms = (t0 + n * 50_000_000L - System.nanoTime()) / 1_000_000; if (ms > 0) Thread.sleep(ms); sentAt[n] = t0 + n * 50_000_000L; byte[] body = new byte[SIZE]; java.nio.ByteBuffer.wrap(body).putInt(n);
            for (int i = 0; i < PHONES; i++) way.send(i, body); most = Math.max(most, way.pending());
        }
        Thread.sleep(700); var line = "%s%,5.0fms        쌓인 것 %2d개, 받은 것 %3d개, 마지막 %s%s".formatted(pad(name, 26), percentile(delay, 100), most, slowGot.get(), slowLast.get() < 0 ? "없음" : slowLast.get() + 1 + "번째", closed.get() ? ", 끊김" : "");
        for (var k : ours) k.close(); server.close(); pool.shutdownNow(); return line;
    }
    static Way loop(List<Socket> all) { return new Way() { public void send(int p, byte[] b) throws Exception { all.get(p).getOutputStream().write(b); } public int pending() { return 0; } }; }

    static Way queued(List<Socket> all) {
        var boxes = new ArrayList<BlockingQueue<byte[]>>(); for (var k : all) { var q = new LinkedBlockingQueue<byte[]>(); boxes.add(q); Thread.ofPlatform().daemon().start(() -> { try { while (true) k.getOutputStream().write(q.take()); } catch (Exception e) { /* 끊김 */ } }); }
        return new Way() { public void send(int p, byte[] b) { boxes.get(p).add(b); } public int pending() { return boxes.getFirst().size(); } };
    }
    // #region latest
    /** 단말마다 칸 하나. 아직 못 보낸 것이 있으면 새것으로 바꿔 놓아요. */
    static Way latest(List<Socket> all, long giveUpMs) {
        record Box(AtomicReference<byte[]> next, Semaphore ready, AtomicLong since) {}
        var boxes = all.stream().map(k -> new Box(new AtomicReference<>(), new Semaphore(0),
            new AtomicLong(Long.MAX_VALUE))).toList();
        for (int i = 0; i < all.size(); i++) {
            var k = all.get(i); var box = boxes.get(i);
            Thread.ofPlatform().daemon().start(() -> { try { while (true) {
                box.ready.acquire();
                byte[] body = box.next.getAndSet(null);
                box.since.set(System.currentTimeMillis());
                k.getOutputStream().write(body);               // 느린 단말은 여기서 멈춰요
                box.since.set(Long.MAX_VALUE);
            } } catch (Exception e) { /* 끊긴 단말 */ } });
        }
        return new Way() {
            public void send(int p, byte[] body) throws IOException {
                var box = boxes.get(p);
                if (box.next.getAndSet(body) == null) box.ready.release();
                if (System.currentTimeMillis() - box.since.get() > giveUpMs)
                    all.get(p).close();                         // 너무 오래 안 읽어요
            }
            public int pending() { return boxes.getFirst().next.get() == null ? 0 : 1; }
        };
    }
    // #endregion
    public static void main(String[] a) throws Exception {
        say("보내는 방법            나머지 49명의 가장 늦은 것   느린 한 명");
        try (var four = Executors.newFixedThreadPool(4)) {
            for (var f : four.invokeAll(List.<Callable<String>>of(() -> run("차례로 모두에게", SlowClient::loop), () -> run("단말마다 줄 하나", SlowClient::queued),
                () -> run("단말마다 마지막 것만", s -> latest(s, 60_000)), () -> run("마지막 것만, 1초면 끊기", s -> latest(s, 1_000))))) say("%s", f.get());
        } System.exit(0);
    }
}
