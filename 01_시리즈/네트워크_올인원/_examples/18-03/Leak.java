import io.netty.buffer.*;
import io.netty.channel.*;
import io.netty.channel.embedded.EmbeddedChannel;

/** 받은 버퍼를 놓아주지 않는 핸들러.  Leak.java */
class Leak extends ChannelInboundHandlerAdapter {
    @Override public void channelRead(ChannelHandlerContext ctx, Object msg) { }        // release()도 fireChannelRead()도 안 불러요
    public static void main(String[] args) throws Exception {
        var ch = new EmbeddedChannel(new Leak());
        for (int i = 0; i < 200; i++) { ch.writeInbound(PooledByteBufAllocator.DEFAULT.directBuffer(1024).writeInt(i)); if (i % 50 == 0) { System.gc(); Thread.sleep(50); } }
    }
}
