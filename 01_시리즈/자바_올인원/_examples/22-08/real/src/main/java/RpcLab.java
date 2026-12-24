import com.google.protobuf.InvalidProtocolBufferException;
import io.grpc.Attributes;
import io.grpc.Context;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.ServerTransportFilter;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.StreamObserver;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import shop.proto.Numbers;
import shop.proto.Order;
import shop.proto.OrderEvent;
import shop.proto.OrderOld;
import shop.proto.OrderReused;
import shop.proto.OrderServiceGrpc;
import shop.proto.PlaceReply;
import shop.proto.PlaceRequest;
import shop.proto.StockServiceGrpc;
import shop.proto.WatchRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 22-08 ⑦~⑨ 진짜 Protobuf·gRPC·Jackson 3: mvn -q compile exec:exec (shop.proto에서 자바 코드를 만들어요) */
public class RpcLab {
    static final HexFormat HEX = HexFormat.ofDelimiter(" ");
    /** 본문 ④에서 손으로 인코딩한 48바이트 */
    static final String BY_HAND = "08 81 80 80 80 80 80 80 10 12 0a ec 9e 90 eb b0 94 20 ec b1 85 18 02 22 05 31 39 2e 39 30 28 c2 b9 8c d7 06 32 04 62 6f 6f 6b 32 04 67 69 66 74";

    public static void main(String[] args) throws Exception {
        protobuf();
        grpc();
        jackson3();
        System.exit(0);
    }

    // ⑦ ------------------------------------------------------------------
    static void protobuf() throws InvalidProtocolBufferException {
        Order order = Order.newBuilder().setId(9007199254740993L).setItem("자바 책").setQty(2).setPrice("19.90")
                .setAtSeconds(Instant.parse("2026-10-29T10:15:30Z").getEpochSecond()).addTags("book").addTags("gift").build();
        byte[] b = order.toByteArray();
        System.out.println("⑦ 진짜 Protobuf 4.37 — " + b.length + "바이트, 본문에서 손으로 만든 바이트와 같은가? " + HEX.formatHex(b).equals(BY_HAND));
        OrderOld old = OrderOld.parseFrom(b);
        System.out.println("  옛 스키마로 읽기 → id=" + old.getId() + ", item=" + old.getItem() + ", qty=" + old.getQty() + " | 모르는 필드 번호 " + old.getUnknownFields().asMap().keySet() + "는 버리지 않고 들고 있음");
        System.out.println("  옛 프로그램이 qty만 3으로 고쳐 다시 보내면 → 새 스키마로 읽은 price=" + Order.parseFrom(old.toBuilder().setQty(3).build().toByteArray()).getPrice() + ", tags=" + Order.parseFrom(old.toByteArray()).getTagsList());
        System.out.println("  4번을 다른 뜻으로 재사용한 스키마로 읽기 → coupon=\"" + OrderReused.parseFrom(b).getCoupon() + "\"  ← 가격이 쿠폰 번호가 됨");
        System.out.println("  -1000을 int64로 " + Numbers.newBuilder().setPlain(-1000).build().getSerializedSize() + "바이트, sint64로 " + Numbers.newBuilder().setZigzag(-1000).build().getSerializedSize() + "바이트 | 값이 0이면 " + Numbers.newBuilder().setPlain(0).build().getSerializedSize() + "바이트(아예 안 실어요)");
    }

    // ⑧ ------------------------------------------------------------------
    static final AtomicInteger CONNECTIONS = new AtomicInteger();
    static final List<String> SEEN = new CopyOnWriteArrayList<>();

    static void grpc() throws Exception {
        System.out.println("\n⑧ 진짜 gRPC 1.86 — 서버 스트리밍, 마감 시간, 연결 하나 나눠 쓰기");
        Server stock = server(new StockServiceGrpc.StockServiceImplBase() {
            @Override public void reserve(PlaceRequest r, StreamObserver<PlaceReply> out) {
                SEEN.add("재고 서버가 본 남은 시간 " + (Context.current().getDeadline() == null ? "없음" : "약 " + Math.round(Context.current().getDeadline().timeRemaining(TimeUnit.MILLISECONDS) / 50.0) * 50 + "ms"));
                for (int i = 0; i < 100 && !Context.current().isCancelled(); i++) sleep(10);                 // 1초짜리 느린 일, 취소되면 그만
                SEEN.add("재고 서버: 취소됨? " + Context.current().isCancelled());
                if (!Context.current().isCancelled()) { out.onNext(PlaceReply.newBuilder().setMessage("예약").build()); out.onCompleted(); }
            }
        });
        ManagedChannel toStock = channel(stock);
        Server orders = server(new OrderServiceGrpc.OrderServiceImplBase() {
            @Override public void place(PlaceRequest r, StreamObserver<PlaceReply> out) {
                if (r.getItem().isEmpty()) { out.onError(Status.INVALID_ARGUMENT.withDescription("item이 비었어요").asRuntimeException()); return; }
                if (r.getItem().equals("느린 재고")) {
                    try { StockServiceGrpc.newBlockingStub(toStock).reserve(r); }                               // 마감 시간을 따로 안 줬는데도
                    catch (StatusRuntimeException e) { SEEN.add("주문 서버가 받은 것 " + e.getStatus().getCode()); out.onError(e); return; }
                } else sleep(50);
                out.onNext(PlaceReply.newBuilder().setMessage("주문 완료: " + r.getItem() + " × " + r.getQty()).build());
                out.onCompleted();
            }
            @Override public void watch(WatchRequest r, StreamObserver<OrderEvent> out) {
                String[] st = {"결제됨", "포장 중", "출고"};
                for (int i = 0; i < r.getCount(); i++) { out.onNext(OrderEvent.newBuilder().setSeq(i + 1).setStatus(st[i % 3]).build()); sleep(100); }
                out.onCompleted();
            }
        });
        ManagedChannel ch = channel(orders);
        var stub = OrderServiceGrpc.newBlockingStub(ch);

        PlaceRequest book = PlaceRequest.newBuilder().setItem("자바 책").setQty(2).build();
        System.out.println("  Place → " + stub.withDeadlineAfter(3, TimeUnit.SECONDS).place(book).getMessage());
        long t = System.nanoTime();
        List<String> events = new ArrayList<>();
        stub.watch(WatchRequest.newBuilder().setCount(3).build()).forEachRemaining(e -> events.add(e.getStatus() + "(" + Math.round((System.nanoTime() - t) / 1e8) * 100 + "ms쯤)"));
        System.out.println("  Watch(서버 스트리밍) → " + events);
        try { stub.place(PlaceRequest.getDefaultInstance()); } catch (StatusRuntimeException e) { System.out.println("  빈 item → " + e.getMessage()); }

        try { stub.withDeadlineAfter(300, TimeUnit.MILLISECONDS).place(PlaceRequest.newBuilder().setItem("느린 재고").build()); }
        catch (StatusRuntimeException e) { System.out.println("  300ms 마감 → 클라이언트가 받은 것 " + e.getStatus().getCode()); }
        sleep(300);
        SEEN.stream().sorted((a, b) -> Boolean.compare(b.contains("남은"), a.contains("남은"))).forEach(s -> System.out.println("      " + s));

        CONNECTIONS.set(0);
        ManagedChannel one = channel(orders);
        var s1 = OrderServiceGrpc.newBlockingStub(one);
        s1.place(book);
        long t2 = System.nanoTime();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<PlaceReply>> l = new ArrayList<>();
            for (int i = 0; i < 100; i++) l.add(ex.submit(() -> s1.place(book)));
            for (var f : l) f.get();
        }
        System.out.printf("  50ms 걸리는 호출 100개를 동시에 → %d ms, 그동안 쓴 TCP 연결 %d개%n", (System.nanoTime() - t2) / 1_000_000, CONNECTIONS.get());
        for (var c : List.of(one, ch, toStock)) c.shutdownNow();
        orders.shutdownNow(); stock.shutdownNow();
    }

    static Server server(io.grpc.BindableService s) throws Exception {
        return NettyServerBuilder.forAddress(new InetSocketAddress("127.0.0.1", 0)).addService(s).executor(Executors.newVirtualThreadPerTaskExecutor())
                .addTransportFilter(new ServerTransportFilter() { @Override public Attributes transportReady(Attributes a) { CONNECTIONS.incrementAndGet(); return a; } })
                .build().start();
    }
    static ManagedChannel channel(Server s) { return NettyChannelBuilder.forAddress("127.0.0.1", s.getPort()).usePlaintext().build(); }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    // ⑨ ------------------------------------------------------------------
    public record Stock(String item, int qty, BigDecimal price, Instant at) { }

    static void jackson3() {
        JsonMapper om = JsonMapper.builder().build();
        System.out.println("\n⑨ Jackson " + om.version() + " — 아무 설정 없이");
        System.out.println("  쓰기 → " + om.writeValueAsString(new Stock("펜", 1, new BigDecimal("1.50"), Instant.parse("2026-10-29T10:15:30Z"))));
        System.out.println("  모르는 필드 → " + om.readValue("{\"item\":\"펜\",\"qty\":3,\"warehouse\":\"서울\"}", Stock.class));
        for (String json : new String[] {"{\"item\":\"펜\",\"price\":1.5}", "{\"item\":\"펜\",\"qty\":\"셋\"}"}) {
            try { System.out.println("  " + json + " → " + om.readValue(json, Stock.class)); }
            catch (JacksonException e) { System.out.println("  " + json + " → " + e.getClass().getSimpleName() + ": " + e.getOriginalMessage()); }
        }
        System.out.println("  JacksonException은 RuntimeException? " + RuntimeException.class.isAssignableFrom(JacksonException.class));
    }
}
