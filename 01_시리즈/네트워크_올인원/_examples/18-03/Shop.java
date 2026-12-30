import io.netty.bootstrap.*;
import io.netty.channel.*;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.*;
import io.netty.handler.codec.LineBasedFrameDecoder;
import io.netty.handler.codec.string.*;
import java.io.*;
import java.net.Socket;
import java.util.concurrent.*;

/** 이벤트 루프 둘로 손님 넷을 맡는 가게.  Shop.java who|loop|offload */
class Shop extends SimpleChannelInboundHandler<String> {
    static String how;
    static final ExecutorService helpers = Executors.newVirtualThreadPerTaskExecutor();

    @Override protected void channelRead0(ChannelHandlerContext ctx, String line) throws Exception {
        if (how.equals("who")) System.out.printf("%-5s %-8s 스레드 %s%n", line.split(" ")[0], line.split(" ")[1], Thread.currentThread().getName().replaceAll(".*-(\\d+)$", "루프 $1"));
        if (!line.startsWith("slow")) { ctx.writeAndFlush("ok\n"); return; }
        if (how.equals("loop")) { Thread.sleep(1000); ctx.writeAndFlush("ok\n"); }                       // 이벤트 루프를 붙잡아요
        else helpers.execute(() -> { nap(); ctx.writeAndFlush("ok\n"); });                               // 도우미 스레드에 맡겨요
    }

    static void nap() { try { Thread.sleep(1000); } catch (InterruptedException e) { throw new RuntimeException(e); } }

    public static void main(String[] args) throws Exception {
        how = args[0];
        var boss = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());                        // 문을 지켜요
        var workers = new MultiThreadIoEventLoopGroup(2, NioIoHandler.newFactory());                     // 손님을 맡아요
        var door = new ServerBootstrap().group(boss, workers).channel(NioServerSocketChannel.class)
            .childHandler(new ChannelInitializer<Channel>() {
                @Override protected void initChannel(Channel ch) {
                    ch.pipeline().addLast(new LineBasedFrameDecoder(1024), new StringDecoder(), new StringEncoder(), new Shop());
                }
            }).bind("127.0.0.1", 0).sync().channel();
        int port = ((java.net.InetSocketAddress) door.localAddress()).getPort();
        String[] names = {"mina", "jun", "boss", "guest"}; var s = new Socket[4];
        for (int i = 0; i < 4; i++) { s[i] = new Socket("127.0.0.1", port); Thread.sleep(100); }          // 들어온 차례를 고정해요
        if (how.equals("who")) {
            for (int round = 1; round <= 2; round++) for (int i = 0; i < 4; i++) { say(s[i], names[i] + " hi" + round + "\n"); Thread.sleep(50); }
            say(s[0], "mina bi"); Thread.sleep(100); say(s[0], "ke-12\n"); Thread.sleep(100);             // 한 줄을 둘로 나눠 보내요
        } else {
            say(s[0], "warm\n"); s[0].getInputStream().readNBytes(3);
            long t = System.nanoTime(); say(s[0], "slow\n"); Thread.sleep(20);
            var done = new ConcurrentSkipListMap<Integer, Long>(); var threads = new Thread[4];
            for (int i = 0; i < 4; i++) { int n = i; if (n > 0) say(s[n], "hi\n");
                threads[n] = Thread.startVirtualThread(() -> { try { s[n].getInputStream().readNBytes(3); done.put(n, (System.nanoTime() - t) / 1_000_000 - (n > 0 ? 20 : 0)); } catch (IOException e) { } }); }
            for (var th : threads) th.join();
            done.forEach((n, ms) -> System.out.printf("%-6s %-5s %,6dms%n", names[n], n == 0 ? "slow" : "hi", ms));
        }
        System.exit(0);
    }

    static void say(Socket s, String text) throws IOException { s.getOutputStream().write(text.getBytes()); }
}
