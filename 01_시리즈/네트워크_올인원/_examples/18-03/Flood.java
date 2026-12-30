import io.netty.bootstrap.*;
import io.netty.buffer.*;
import io.netty.channel.*;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.*;
import java.net.Socket;

/** 안 읽는 손님에게 100MB를 보내요.  Flood.java push|polite */
class Flood extends ChannelInboundHandlerAdapter {
    static boolean polite; static volatile Channel guest; static long sent; static final int PIECE = 10_000, ALL = 100_000_000;

    @Override public void channelActive(ChannelHandlerContext ctx) { guest = ctx.channel(); pour(ctx); }
    @Override public void channelWritabilityChanged(ChannelHandlerContext ctx) { if (polite) pour(ctx); }   // 자리가 나면 이어 보내요
    void pour(ChannelHandlerContext ctx) {
        while (sent < ALL && (!polite || ctx.channel().isWritable())) { ctx.writeAndFlush(ctx.alloc().directBuffer(PIECE).writeZero(PIECE)); sent += PIECE; }
    }
    static void show(String when) {
        System.out.printf("%-14s 맡긴 것 %,11d  앱에 쌓인 것 %,11d  힙 밖 %,4dMB%n", when, sent, guest.unsafe().outboundBuffer().totalPendingWriteBytes(), ((ByteBufAllocatorMetricProvider) guest.alloc()).metric().usedDirectMemory() / 1_000_000);
    }
    public static void main(String[] args) throws Exception {
        polite = args[0].equals("polite"); var loops = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        var door = new ServerBootstrap().group(loops).channel(NioServerSocketChannel.class).childHandler(new ChannelInitializer<Channel>() {
            @Override protected void initChannel(Channel ch) { ch.pipeline().addLast(new Flood()); } }).bind("127.0.0.1", 0).sync().channel();
        var s = new Socket("127.0.0.1", ((java.net.InetSocketAddress) door.localAddress()).getPort());
        Thread.sleep(1500); show("안 읽는 동안");
        s.getInputStream().readNBytes(50_000_000); Thread.sleep(300); show("50MB 읽은 뒤");
        System.exit(0);
    }
}
