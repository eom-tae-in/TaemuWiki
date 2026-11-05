import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Netty의 뼈대만 흉내 낸 200줄짜리 미니 판이에요(22-06 실습용).
 *   EventLoop  = 스레드 하나 + Selector 하나 + 작업 큐. 맡은 채널의 모든 일은 이 스레드에서만.
 *   Channel    = 연결 하나. 나가는 바이트 큐와 쓰기 가능 여부(수위표)를 가짐.
 *   Pipeline   = 처리기 목록. 들어오는 일은 앞→뒤, 나가는 일은 뒤→앞으로 흘러요.
 */
public final class MiniNetty {
    private MiniNetty() { }

    public interface Handler {
        default void channelActive(Ctx ctx) { ctx.fireActive(); }
        default void channelRead(Ctx ctx, Object msg) { ctx.fireRead(msg); }
        default void write(Ctx ctx, Object msg) { ctx.write(msg); }
    }

    public static final class Ctx {
        final Pipeline p; final int idx;
        Ctx(Pipeline p, int idx) { this.p = p; this.idx = idx; }
        public void fireActive() { p.active(idx + 1); }
        public void fireRead(Object msg) { p.read(idx + 1, msg); }
        public void write(Object msg) { p.write(idx - 1, msg); }
        public Channel channel() { return p.ch; }
    }

    public static final class Pipeline {
        final List<Handler> hs; final Channel ch;
        Pipeline(Channel ch, List<Handler> hs) { this.ch = ch; this.hs = hs; }
        void active(int i) { if (i < hs.size()) hs.get(i).channelActive(new Ctx(this, i)); }
        void read(int i, Object msg) { if (i < hs.size()) hs.get(i).channelRead(new Ctx(this, i), msg); }
        void write(int i, Object msg) { if (i >= 0) hs.get(i).write(new Ctx(this, i), msg); else ch.enqueue((ByteBuffer) msg); }
    }

    public static final class Channel {
        final SocketChannel sc; final EventLoop loop; Pipeline pipeline; SelectionKey key;
        final ArrayDeque<ByteBuffer> outbound = new ArrayDeque<>();
        volatile long pending; volatile boolean writable = true;
        final long high, low;
        Channel(SocketChannel sc, EventLoop loop, long high, long low) { this.sc = sc; this.loop = loop; this.high = high; this.low = low; }

        /** 어느 스레드에서 불러도 돼요. 이벤트 루프 밖이면 루프의 작업 큐로 넘겨요. */
        public void write(Object msg) {
            if (!loop.inLoop()) { loop.execute(() -> write(msg)); return; }
            pipeline.write(pipeline.hs.size() - 1, msg);
        }
        public boolean isWritable() { return writable; }
        public long pendingBytes() { return pending; }
        public EventLoop eventLoop() { return loop; }

        void enqueue(ByteBuffer b) {
            outbound.add(b);
            pending += b.remaining();
            if (pending > high) writable = false;
            flush();
        }

        void flush() {
            try {
                while (!outbound.isEmpty()) {
                    ByteBuffer head = outbound.peek();
                    int n = sc.write(head);                      // 커널 보내기 버퍼가 차면 일부만, 또는 0바이트만 써져요
                    pending -= n;
                    if (head.hasRemaining()) { key.interestOps(SelectionKey.OP_READ | SelectionKey.OP_WRITE); break; }
                    outbound.poll();
                }
                if (outbound.isEmpty()) key.interestOps(SelectionKey.OP_READ);
                if (!writable && pending < low) writable = true;
            } catch (IOException e) { close(); }
        }

        void close() { try { key.cancel(); sc.close(); } catch (IOException ignored) { } }
    }

    public static final class EventLoop implements Executor {
        final Selector selector; final Thread thread; final String name;
        final ConcurrentLinkedQueue<Runnable> tasks = new ConcurrentLinkedQueue<>();
        volatile boolean running = true;
        final AtomicInteger channels = new AtomicInteger();

        EventLoop(String name) throws IOException {
            this.name = name;
            selector = Selector.open();
            thread = Thread.ofPlatform().name(name).daemon().start(this::loop);
        }
        public boolean inLoop() { return Thread.currentThread() == thread; }
        public void execute(Runnable r) { tasks.add(r); selector.wakeup(); }

        void loop() {
            ByteBuffer buf = ByteBuffer.allocate(4096);
            while (running) {
                try {
                    selector.select();
                    for (Iterator<SelectionKey> it = selector.selectedKeys().iterator(); it.hasNext(); ) {
                        SelectionKey k = it.next(); it.remove();
                        if (!k.isValid()) continue;
                        if (k.isAcceptable()) ((Runnable) k.attachment()).run();
                        else {
                            Channel ch = (Channel) k.attachment();
                            if (k.isWritable()) ch.flush();
                            if (k.isValid() && k.isReadable()) {
                                buf.clear();
                                int n = ch.sc.read(buf);
                                if (n < 0) { ch.close(); continue; }
                                buf.flip();
                                ByteBuffer copy = ByteBuffer.allocate(n).put(buf).flip();
                                ch.pipeline.read(0, copy);
                            }
                        }
                    }
                    Runnable r;
                    while ((r = tasks.poll()) != null) r.run();
                } catch (IOException | CancelledKeyException e) { /* 연결 하나의 오류는 그 연결만 */ }
            }
        }

        void register(SocketChannel sc, Supplier<List<Handler>> handlers, long high, long low) {
            execute(() -> {
                try {
                    sc.configureBlocking(false);
                    Channel ch = new Channel(sc, this, high, low);
                    ch.pipeline = new Pipeline(ch, handlers.get());
                    ch.key = sc.register(selector, SelectionKey.OP_READ, ch);
                    channels.incrementAndGet();
                    ch.pipeline.active(0);
                } catch (IOException e) { throw new RuntimeException(e); }
            });
        }
        void shutdown() { running = false; selector.wakeup(); }
    }

    /** 보스 루프 하나(accept 전담) + 워커 루프 n개(읽기·쓰기). 새 연결은 워커에게 차례로 나눠 줘요. */
    public static final class Server implements AutoCloseable {
        final EventLoop boss; final List<EventLoop> workers = new ArrayList<>(); final ServerSocketChannel ssc;
        final AtomicInteger next = new AtomicInteger();
        public Server(int workerCount, Supplier<List<Handler>> handlers, long high, long low) throws IOException {
            boss = new EventLoop("boss");
            for (int i = 0; i < workerCount; i++) workers.add(new EventLoop("worker-" + i));
            ssc = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
            ssc.configureBlocking(false);
            CountDownLatch ready = new CountDownLatch(1);
            boss.execute(() -> {
                try {
                    ssc.register(boss.selector, SelectionKey.OP_ACCEPT, (Runnable) () -> {
                        try {
                            SocketChannel sc;
                            while ((sc = ssc.accept()) != null) workers.get(next.getAndIncrement() % workers.size()).register(sc, handlers, high, low);
                        } catch (IOException e) { throw new RuntimeException(e); }
                    });
                } catch (IOException e) { throw new RuntimeException(e); }
                ready.countDown();
            });
            try { ready.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
        }
        public int port() { return ssc.socket().getLocalPort(); }
        public void close() throws IOException { boss.shutdown(); workers.forEach(EventLoop::shutdown); ssc.close(); }
    }

    // ── 자주 쓰는 처리기 ───────────────────────────────────────────────
    /** 4바이트 길이 + 내용으로 된 프레임을 모아요. 조각나 와도, 붙어 와도. */
    public static final class LengthFieldDecoder implements Handler {
        ByteBuffer cum = ByteBuffer.allocate(0);
        final List<String> log;
        public LengthFieldDecoder(List<String> log) { this.log = log; }
        public void channelRead(Ctx ctx, Object msg) {
            ByteBuffer in = (ByteBuffer) msg;
            ByteBuffer merged = ByteBuffer.allocate(cum.remaining() + in.remaining()).put(cum).put(in).flip();
            int frames = 0;
            while (merged.remaining() >= 4 && merged.remaining() >= 4 + merged.getInt(merged.position())) {
                int len = merged.getInt();
                byte[] b = new byte[len];
                merged.get(b);
                frames++;
                ctx.fireRead(b);
            }
            cum = merged.slice();
            if (log != null) log.add("    [디코더] read " + in.limit() + "바이트 → 프레임 " + frames + "개, 남은 조각 " + cum.remaining() + "바이트");
        }
    }

    public static final class StringDecoder implements Handler {
        public void channelRead(Ctx ctx, Object msg) { ctx.fireRead(new String((byte[]) msg, StandardCharsets.UTF_8)); }
    }

    public static final class StringEncoder implements Handler {
        public void write(Ctx ctx, Object msg) { ctx.write(((String) msg).getBytes(StandardCharsets.UTF_8)); }
    }

    public static final class LengthFieldPrepender implements Handler {
        public void write(Ctx ctx, Object msg) {
            byte[] b = (byte[]) msg;
            ctx.write(ByteBuffer.allocate(4 + b.length).putInt(b.length).put(b).flip());
        }
    }
}
