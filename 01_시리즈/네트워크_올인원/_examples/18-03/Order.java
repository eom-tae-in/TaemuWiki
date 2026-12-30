import io.netty.buffer.*;
import io.netty.channel.*;
import io.netty.channel.embedded.EmbeddedChannel;

/** 핸들러가 불리는 차례. 네트워크 없이 파이프라인만 돌려요.  Order.java */
class Order {
    static class In extends ChannelInboundHandlerAdapter {
        final String name; In(String name) { this.name = name; }
        @Override public void channelRead(ChannelHandlerContext ctx, Object m) { System.out.print(" " + name); ctx.fireChannelRead(m); }
    }
    static class Out extends ChannelOutboundHandlerAdapter {
        final String name; Out(String name) { this.name = name; }
        @Override public void write(ChannelHandlerContext ctx, Object m, ChannelPromise p) { System.out.print(" " + name); ctx.write(m, p); }
    }
    static class App extends ChannelInboundHandlerAdapter {
        final boolean near; App(boolean near) { this.near = near; }
        @Override public void channelRead(ChannelHandlerContext ctx, Object m) { System.out.print(" 가게 |"); if (near) ctx.write(m); else ctx.channel().write(m); }
    }
    public static void main(String[] args) {
        for (boolean near : new boolean[] {true, false}) {
            System.out.printf("%-20s", near ? "ctx.write" : "channel().write");
            var ch = new EmbeddedChannel(new In("줄자르기"), new Out("암호화"), new In("글자로"), new Out("바이트로"), new App(near), new Out("기록"));
            ch.writeInbound("bike"); ch.finishAndReleaseAll(); System.out.println();
        }
    }
}
