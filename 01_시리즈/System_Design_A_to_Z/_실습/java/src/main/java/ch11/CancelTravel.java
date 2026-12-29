package ch11;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import io.grpc.*;
import io.grpc.stub.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.*;

/** 부르는 쪽이 200ms만 기다릴 때, 불린 쪽은 언제까지 일할까요? 같은 1초짜리 일을 HTTP와 gRPC로 불러요. */
public class CancelTravel {
    // .proto 없이 글자만 주고받는 가장 작은 gRPC 메서드
    static final MethodDescriptor.Marshaller<String> TEXT = new MethodDescriptor.Marshaller<>() {
        public InputStream stream(String s) { return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)); }
        public String parse(InputStream in) { try { return new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (IOException e) { throw new UncheckedIOException(e); } }
    };
    static final MethodDescriptor<String, String> PRICE = MethodDescriptor.<String, String>newBuilder().setType(MethodDescriptor.MethodType.UNARY)
        .setFullMethodName("fee.Fee/Price").setRequestMarshaller(TEXT).setResponseMarshaller(TEXT).build();

    // #region work
    /** 100ms짜리 일을 열 번. 그만두라는 신호를 볼 수 있으면 사이마다 확인해요. */
    static int work(BooleanSupplier stop) {
        for (int i = 1; i <= 10; i++) { if (stop.getAsBoolean()) return i - 1; nap(100); }
        return 10;
    }
    // #endregion
    static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
    interface BooleanSupplier { boolean getAsBoolean(); }

    public static void main(String[] a) throws Exception {
        var steps = new LinkedBlockingQueue<Integer>();
        var web = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); web.setExecutor(Executors.newCachedThreadPool());
        web.createContext("/", x -> { try (x) { int n = work(() -> false); steps.add(n); x.sendResponseHeaders(200, -1); } });
        web.start();
        var http = HttpClient.newHttpClient();
        try { http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + web.getAddress().getPort() + "/")).timeout(Duration.ofMillis(200)).build(), HttpResponse.BodyHandlers.discarding()); }
        catch (HttpTimeoutException e) { say("[HTTP]  앱: 200ms 만에 포기"); }
        say("        서버: %d/10까지 일함", steps.take());

        // #region grpc
        ServerCalls.UnaryMethod<String, String> price = (ask, answer) -> {
            var context = Context.current();          // 부른 쪽의 마감 시각이 따라와요
            steps.add(work(context::isCancelled));    // 100ms마다 "그만할까요?"를 확인
            if (context.isCancelled()) return;
            answer.onNext("700원"); answer.onCompleted();
        };
        // #endregion
        var service = ServerServiceDefinition.builder("fee.Fee").addMethod(PRICE, ServerCalls.asyncUnaryCall(price)).build();
        var server = ServerBuilder.forPort(0).addService(service).executor(Executors.newCachedThreadPool()).build().start();
        var channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
        while (channel.getState(true) != ConnectivityState.READY) nap(20);     // 연결부터 맺어요. 200ms를 연결에 다 쓰면 서버는 요청을 못 봐요
        try { ClientCalls.blockingUnaryCall(channel, PRICE, CallOptions.DEFAULT.withDeadlineAfter(200, TimeUnit.MILLISECONDS), "R1"); }
        catch (StatusRuntimeException e) { say("[gRPC]  앱: %s", e.getStatus().getCode()); }
        var last = steps.poll(5, TimeUnit.SECONDS);
        say("        서버: %s", last == null ? "요청이 닿지 못함" : last + "/10까지 일함");
        channel.shutdownNow(); server.shutdownNow(); web.stop(0); System.exit(0);
    }
}
