import static java.nio.charset.StandardCharsets.UTF_8;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.WriteBufferWaterMark;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.LengthFieldPrepender;
import io.netty.handler.codec.string.StringDecoder;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.util.IllegalReferenceCountException;
import io.netty.util.ReferenceCountUtil;
import io.netty.util.ResourceLeakDetector;
import io.netty.util.ResourceLeakDetectorFactory;
import io.netty.util.concurrent.DefaultEventExecutorGroup;
import io.netty.util.concurrent.EventExecutorGroup;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** 22-06 ⑤~⑧ 진짜 Netty 4.2로 미니 Netty의 실험을 다시: mvn -q compile exec:exec */
public class NettyLab {
    static final EventLoopGroup BOSS = group(1), WORKERS = group(1);              // 일부러 워커 루프 1개
    static final EventExecutorGroup BUSINESS = new DefaultEventExecutorGroup(16);
    static final List<String> LOG = new CopyOnWriteArrayList<>();

    static EventLoopGroup group(int n) { return new MultiThreadIoEventLoopGroup(n, NioIoHandler.newFactory()); }

    static final List<String> LEAKS = new CopyOnWriteArrayList<>();

    public static void main(String[] args) throws Exception {
        catchLeaks();
        pipeline();
        blocking();
        backpressure();
        byteBuf();
        System.exit(0);
    }

    /** 누수 보고를 로그 대신 LEAKS에 모으기. 기본값은 1%쯤만 골라 추적해요 */
    static void catchLeaks() {
        ResourceLeakDetector.setLevel(ResourceLeakDetector.Level.PARANOID);                // 모든 버퍼를 추적(테스트용)
        ResourceLeakDetectorFactory.setResourceLeakDetectorFactory(new ResourceLeakDetectorFactory() {
            @Override public <T> ResourceLeakDetector<T> newResourceLeakDetector(Class<T> type, int samplingInterval, long maxActive) { return newResourceLeakDetector(type, samplingInterval); }
            @Override public <T> ResourceLeakDetector<T> newResourceLeakDetector(Class<T> type, int samplingInterval) {
                return new ResourceLeakDetector<T>(type, samplingInterval) {
                    @Override protected boolean needReport() { return true; }
                    @Override protected void reportTracedLeak(String resourceType, String records) { LEAKS.add(records.lines().dropWhile(l -> !l.startsWith("Created at")).filter(l -> l.contains("NettyLab")).findFirst().orElse("?").strip()); }
                    @Override protected void reportUntracedLeak(String resourceType) { LEAKS.add("?"); }
                };
            }
        });
    }

    /** 본문의 서버. offload면 업무 처리기를 BUSINESS 스레드에서 */
    static Channel server(boolean offload) throws Exception {
        return new ServerBootstrap().group(BOSS, WORKERS)
                .channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override protected void initChannel(SocketChannel ch) {
                        ch.pipeline()
                          .addLast(new ChannelInboundHandlerAdapter() {            // 맨 앞에서 읽은 크기만 기록
                              @Override public void channelRead(ChannelHandlerContext ctx, Object msg) { LOG.add("read " + ((ByteBuf) msg).readableBytes() + "바이트"); ctx.fireChannelRead(msg); }
                          })
                          .addLast(new LengthFieldBasedFrameDecoder(1 << 20, 0, 4, 0, 4))      // 최대 1MB, 길이 4바이트를 떼고 넘김
                          .addLast(new LengthFieldPrepender(4))
                          .addLast(new StringDecoder(UTF_8), new StringEncoder(UTF_8))
                          .addLast(offload ? BUSINESS : null, "order", new SimpleChannelInboundHandler<String>() {
                              @Override protected void channelRead0(ChannelHandlerContext ctx, String msg) throws Exception {
                                  LOG.add("업무 처리기 \"" + msg + "\" (" + Thread.currentThread().getName().replaceAll("-\\d+-\\d+$", "") + ")");
                                  if (msg.equals("slow")) Thread.sleep(500);
                                  ctx.writeAndFlush("ECHO " + msg.toUpperCase());
                              }
                              @Override public void exceptionCaught(ChannelHandlerContext ctx, Throwable e) { LOG.add("예외 " + e.getClass().getSimpleName() + ": " + e.getMessage()); ctx.close(); }
                          });
                    }
                }).bind(new InetSocketAddress("127.0.0.1", 0)).sync().channel();
    }

    // ⑤ ------------------------------------------------------------------
    static void pipeline() throws Exception {
        System.out.println("⑤ 진짜 Netty 4.2.22 파이프라인 — 첫 프레임은 한 바이트씩, 나머지 둘은 붙여서");
        Channel s = server(false);
        try (Client c = new Client(s)) {
            c.send("warm"); c.receive(); LOG.clear();
            for (byte b : Client.frame("안녕")) { c.out.write(b); c.out.flush(); Thread.sleep(5); }
            String r1 = c.receive();
            c.out.write(Client.frame("hello")); c.out.write(Client.frame("net")); c.out.flush();
            System.out.println("  받은 응답 [" + r1 + ", " + c.receive() + ", " + c.receive() + "]");
            System.out.println("  처리기가 본 순서: 1바이트 read " + LOG.stream().filter(x -> x.equals("read 1바이트")).count() + "번 → " + LOG.stream().filter(x -> !x.equals("read 1바이트")).toList());
            LOG.clear();
            c.out.writeInt(2_000_000_000); c.out.flush();                              // 길이 자리에 20억
            c.in.read();
            System.out.println("  길이 20억을 보내면 → " + LOG.stream().filter(x -> x.startsWith("예외")).toList() + ", 연결 끊김");
        }
        s.close().sync();
    }

    // ⑥ ------------------------------------------------------------------
    static void blocking() throws Exception {
        System.out.println("\n⑥ 이벤트 루프를 막으면 — 워커 루프 1개, 연결 A가 \"slow\"(500ms), 20ms 뒤 연결 B가 \"fast\"");
        for (boolean offload : new boolean[] {false, true}) {
            LOG.clear();
            Channel s = server(offload);
            try (Client a = new Client(s); Client b = new Client(s)) {
                a.send("warm"); a.receive(); b.send("warm"); b.receive();
                a.send("slow");
                Thread.sleep(20);
                long t = System.nanoTime();
                b.send("fast");
                b.receive();
                System.out.printf("  %s → B의 응답까지 %.1f ms | %s%n", offload ? "addLast(business, …)  " : "이벤트 루프에서 그대로", (System.nanoTime() - t) / 1e6, LOG.getLast());
                a.receive();
            }
            s.close().sync();
        }
    }

    // ⑦ ------------------------------------------------------------------
    static void backpressure() throws Exception {
        System.out.println("\n⑦ 역압 — 상대가 읽지 않는데 1MB씩 64번 쓰기(수위표 낮음 1MB·높음 2MB)");
        for (boolean obey : new boolean[] {false, true}) {
            AtomicInteger made = new AtomicInteger(), changes = new AtomicInteger();
            Channel[] child = new Channel[1];
            Channel s = new ServerBootstrap().group(BOSS, WORKERS).channel(NioServerSocketChannel.class)
                    .childOption(ChannelOption.WRITE_BUFFER_WATER_MARK, new WriteBufferWaterMark(1 << 20, 2 << 20))
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override protected void initChannel(SocketChannel ch) {
                            child[0] = ch;
                            ch.pipeline().addLast(new ChannelInboundHandlerAdapter() {
                                @Override public void channelActive(ChannelHandlerContext ctx) { produce(ctx); }
                                @Override public void channelWritabilityChanged(ChannelHandlerContext ctx) { changes.incrementAndGet(); if (obey) produce(ctx); }
                                void produce(ChannelHandlerContext ctx) {
                                    while (made.get() < 64 && (!obey || ctx.channel().isWritable())) { made.incrementAndGet(); ctx.writeAndFlush(Unpooled.wrappedBuffer(new byte[1 << 20])); }
                                }
                            });
                        }
                    }).bind(new InetSocketAddress("127.0.0.1", 0)).sync().channel();
            try (Socket c = new Socket("127.0.0.1", ((InetSocketAddress) s.localAddress()).getPort())) {
                Thread.sleep(700);
                long pending = child[0].unsafe().outboundBuffer().totalPendingWriteBytes();
                System.out.printf("  %s → 만든 조각 %d개, 쌓인 바이트 %d MB, isWritable=%s", obey ? "isWritable()을 지킴" : "무시하고 계속 write", made.get(), pending >> 20, child[0].isWritable());
                long got = 0, want = 64L << 20;
                byte[] buf = new byte[1 << 16];
                while (got < want) got += c.getInputStream().read(buf);
                System.out.println(" → 읽기 시작하자 " + (got >> 20) + "MB 모두 도착, 쓰기 가능 여부가 바뀐 횟수 " + (changes.get() > 1 ? "여러 번" : changes + "번"));
            }
            s.close().sync();
        }
    }

    // ⑧ ------------------------------------------------------------------
    static void byteBuf() throws Exception {
        System.out.println("\n⑧ ByteBuf — 위치 두 개, 참조 카운트, 새는지 검사");
        ByteBuf b = Unpooled.buffer(8);
        b.writeBytes("abc".getBytes(UTF_8));
        String s1 = b.readerIndex() + "/" + b.writerIndex();
        char first = (char) b.readByte();
        b.writeBytes("de".getBytes(UTF_8));                                             // flip()도 compact()도 없이 이어 쓰기
        System.out.println("  abc를 쓴 뒤 읽는 위치/쓰는 위치 " + s1 + " → '" + first + "'를 읽고 de를 쓰면 " + b.readerIndex() + "/" + b.writerIndex() + ", 남은 글자 " + b.toString(UTF_8));
        ByteBuf d = ByteBufAllocator.DEFAULT.directBuffer(16);
        System.out.print("  기본 할당기 " + ByteBufAllocator.DEFAULT.getClass().getSimpleName() + ", 다이렉트? " + d.isDirect() + " | refCnt " + d.refCnt() + " → retain() " + d.retain().refCnt());
        d.release();
        System.out.print(" → release() " + d.refCnt());
        System.out.println(" → release() 반납됨? " + d.release());
        try { d.writeByte(1); } catch (IllegalReferenceCountException e) { System.out.println("  반납한 버퍼에 쓰기 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }

        var alloc = new io.netty.buffer.PooledByteBufAllocator(true);
        for (boolean release : new boolean[] {true, false}) {
            LEAKS.clear();
            for (int i = 0; i < 1000; i++) { ByteBuf x = alloc.directBuffer(256); x.writeInt(i); if (release) ReferenceCountUtil.release(x); }
            for (int i = 0; i < 5; i++) { System.gc(); Thread.sleep(50); alloc.directBuffer(256).release(); }      // 새 버퍼를 빌릴 때 검사해요
            System.out.println("  1,000개를 빌려 " + (release ? "모두 release()" : "반납을 잊으면") + " → 누수 보고 " + (LEAKS.isEmpty() ? "없음" : "나옴, 만든 곳 " + LEAKS.stream().distinct().toList()) + " | 풀이 아직 빌려준 것으로 아는 버퍼 " + alloc.metric().directArenas().stream().mapToLong(x -> x.numActiveAllocations()).sum() + "개");
        }
    }

    static class Client implements AutoCloseable {
        final Socket s; final DataOutputStream out; final DataInputStream in;
        Client(Channel server) throws Exception { s = new Socket("127.0.0.1", ((InetSocketAddress) server.localAddress()).getPort()); s.setTcpNoDelay(true); out = new DataOutputStream(s.getOutputStream()); in = new DataInputStream(s.getInputStream()); }
        static byte[] frame(String m) { byte[] b = m.getBytes(UTF_8); return java.nio.ByteBuffer.allocate(4 + b.length).putInt(b.length).put(b).array(); }
        void send(String m) throws Exception { out.write(frame(m)); out.flush(); }
        String receive() throws Exception { return new String(in.readNBytes(in.readInt()), UTF_8); }
        @Override public void close() throws Exception { s.close(); }
    }
}
