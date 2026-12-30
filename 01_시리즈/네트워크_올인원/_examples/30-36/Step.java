import io.lettuce.core.*;
import java.time.Duration;

/** Redis에 연결해 GET 한 번을 해 보고, 어디서 막혔는지 예외를 바깥부터 안쪽까지 적어요.  java -cp <kv의 lib> Step.java redis://redis:6379 */
class Step {
    public static void main(String[] a) {
        var client = RedisClient.create();
        client.setOptions(ClientOptions.builder().autoReconnect(false).socketOptions(SocketOptions.builder().connectTimeout(Duration.ofSeconds(2)).build()).sslOptions(SslOptions.builder().jdkSslProvider().build()).build());
        for (String url : a) {
            var uri = RedisURI.create(url); uri.setTimeout(Duration.ofSeconds(3)); uri.setVerifyPeer(!url.contains("#")); long t = System.nanoTime();
            try (var c = client.connect(uri)) { System.out.println("됨: " + c.sync().get("bike:7")); }
            catch (Exception e) { for (Throwable x = e; x != null; x = x.getCause()) System.out.println(x.getClass().getSimpleName() + ": " + x.getMessage()); }
            System.out.printf("  %.1f초%n", (System.nanoTime() - t) / 1e9);
        }
        client.shutdown(Duration.ZERO, Duration.ZERO);
    }
}
