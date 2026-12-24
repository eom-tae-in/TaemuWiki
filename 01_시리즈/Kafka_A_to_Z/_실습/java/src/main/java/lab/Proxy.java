package lab;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.apache.kafka.common.protocol.*;
import org.apache.kafka.common.requests.*;

/** 프로그램과 브로커 사이에 서서, 고른 요청이나 응답 하나만 망가뜨려요. PROXY=1로 켠 브로커에서만 써요.
 *  Kafka의 요청과 응답은 [길이 4바이트][내용]이 이어진 모양이라, 길이만 읽으면 한 덩어리씩 자를 수 있어요. */
public final class Proxy implements AutoCloseable {
    public enum Do { PASS, DROP_REQUEST, DROP_RESPONSE, CUT_AFTER_WRITE, REFUSE, REFUSE_LATE }

    public static final String BS = Lab.local(Objects.requireNonNullElse(System.getenv("PROXY_BS"), ""));
    private final ServerSocket door = new ServerSocket();
    private final String[] real = System.getenv("PROXY_IN").split(":");
    private final List<Socket> open = new CopyOnWriteArrayList<>();
    /** 몇 번째 보내기(Produce) 요청인지를 받아 어떻게 할지 정해요. 1부터 세요. */
    public volatile Function<Integer, Do> produce = n -> Do.PASS;
    /** 몇 번째 오프셋 커밋(OffsetCommit) 요청인지를 받아 정해요. PASS와 REFUSE만 써요. */
    public volatile Function<Integer, Do> commit = n -> Do.PASS;
    /** 트랜잭션을 끝내는(EndTxn) 요청을 어떻게 할지 정해요. */
    public volatile Function<Integer, Do> endTxn = n -> Do.PASS;
    private final AtomicInteger ends = new AtomicInteger();
    /** 브로커 쪽으로 온 보내기 요청의 수, 오프셋 커밋 요청의 수 */
    public final AtomicInteger seen = new AtomicInteger(), commits = new AtomicInteger();

    public Proxy() throws IOException {
        String[] me = BS.split(":");
        door.setReuseAddress(true);
        door.bind(new InetSocketAddress(me[0], Integer.parseInt(me[1])));
        daemon(() -> { while (true) serve(door.accept()); });
    }

    private void serve(Socket client) throws IOException {
        var broker = new Socket(real[0], Integer.parseInt(real[1]));
        open.add(client); open.add(broker);
        var plans = new ConcurrentHashMap<Integer, Do>();                 // 요청 번호 → 응답을 어떻게 할지
        var stuck = new java.util.concurrent.atomic.AtomicBoolean();      // 한 번 막히면 그 연결은 끝까지 조용해요
        daemon(() -> {
            var in = new DataInputStream(client.getInputStream());
            var late = new java.util.concurrent.atomic.AtomicReference<byte[]>();
            while (true) {
                byte[] body = frame(in);
                var head = ByteBuffer.wrap(body);
                short api = head.getShort(), version = head.getShort(); int id = head.getInt();
                Do plan = api == ApiKeys.PRODUCE.id ? produce.apply(seen.incrementAndGet())
                        : api == ApiKeys.OFFSET_COMMIT.id ? commit.apply(commits.incrementAndGet())
                        : api == ApiKeys.END_TXN.id ? endTxn.apply(ends.incrementAndGet()) : Do.PASS;
                if (plan == Do.DROP_REQUEST) stuck.set(true);
                if (stuck.get()) continue;
                byte[] held = late.getAndSet(null);
                if (plan == Do.REFUSE) { refuse(client, body); continue; }
                if (held != null) refuse(client, held);                    // 다음 요청이 도착한 뒤에야 앞의 것을 거절해요
                if (plan == Do.REFUSE_LATE) {
                    late.set(body);
                    daemon(() -> { Thread.sleep(300); byte[] b = late.getAndSet(null); if (b != null) refuse(client, b); });
                    continue;
                }
                if (plan != Do.PASS) plans.put(id, plan);
                write(broker.getOutputStream(), body);
            }
        }, client, broker);
        daemon(() -> {
            var in = new DataInputStream(broker.getInputStream());
            while (true) {
                byte[] body = frame(in);
                Do plan = plans.getOrDefault(ByteBuffer.wrap(body).getInt(), Do.PASS);
                if (plan == Do.CUT_AFTER_WRITE) throw new EOFException("브로커는 저장했지만 답을 끊어요");
                if (plan == Do.DROP_RESPONSE) stuck.set(true);
                if (!stuck.get()) write(client.getOutputStream(), body);
            }
        }, client, broker);
    }

    /** 브로커까지 보내지 않고 "지금은 안 돼요"(다시 해도 되는 오류)라고 대신 답해요. */
    private static void refuse(Socket client, byte[] body) throws IOException {
        var buffer = ByteBuffer.wrap(body);
        var header = RequestHeader.parse(buffer);
        var request = AbstractRequest.parseRequest(header.apiKey(), header.apiVersion(), new ByteBufferAccessor(buffer)).request;
        var error = header.apiKey() == ApiKeys.PRODUCE ? Errors.KAFKA_STORAGE_ERROR : Errors.COORDINATOR_LOAD_IN_PROGRESS;
        var response = request.getErrorResponse(0, error.exception());
        var reply = header.toResponseHeader();
        var bytes = RequestUtils.serialize(reply.data(), reply.headerVersion(), response.data(), header.apiVersion());
        var out = new byte[bytes.remaining()]; bytes.get(out);
        write(client.getOutputStream(), out);
    }

    private static byte[] frame(DataInputStream in) throws IOException { return in.readNBytes(in.readInt()); }
    private static void write(OutputStream out, byte[] body) throws IOException {
        synchronized (out) { out.write(ByteBuffer.allocate(4 + body.length).putInt(body.length).put(body).array()); out.flush(); }
    }

    private interface Work { void run() throws Exception; }
    private static void daemon(Work work, Socket... both) {
        var t = new Thread(() -> {
            try { work.run(); } catch (Exception closed) { /* 어느 한쪽이 끊으면 둘 다 닫아요 */ }
            for (var s : both) try { s.close(); } catch (IOException ignored) { }
        });
        t.setDaemon(true); t.start();
    }

    @Override public void close() throws IOException { door.close(); for (var s : open) s.close(); }
}
