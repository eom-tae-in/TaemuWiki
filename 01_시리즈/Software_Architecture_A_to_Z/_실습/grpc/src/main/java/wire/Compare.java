package wire;

import io.grpc.Context;
import io.grpc.ManagedChannelBuilder;
import io.grpc.ServerBuilder;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import renamed.v1.NameChanged;
import renamed.v1.NumberReused;
import rewards.v1.Posted;
import rewards.v1.RentalReturned;
import rewards.v1.RewardsGrpc;

/** 같은 반납을 JSON과 Protocol Buffers로 적고, gRPC의 마감 시각이 건너가는지 봐요. 진짜 gRPC 서버를 내 컴퓨터에 띄워요. */
public class Compare {
    static final AtomicBoolean cancelled = new AtomicBoolean(); static volatile long left = -1;

    //#region server
    static class Rewards extends RewardsGrpc.RewardsImplBase {
        @Override public void post(RentalReturned e, StreamObserver<Posted> out) {
            var deadline = Context.current().getDeadline();   // 부른 쪽의 마감
            if (deadline != null)
                left = deadline.timeRemaining(TimeUnit.MILLISECONDS);
            if (e.getRentalId().equals("SLOW")) work();
            out.onNext(Posted.newBuilder()
                    .setResult("POSTED").setPoints(200).build());
            out.onCompleted();
        }
    }
    //#endregion
    static void work() { for (int i = 0; i < 60; i++) { if (Context.current().isCancelled()) { cancelled.set(true); return; } try { Thread.sleep(50); } catch (InterruptedException e) { return; } } }

    public static void main(String[] args) throws Exception {
        var e = RentalReturned.newBuilder().setTenant("A").setEventId("E1").setRentalId("R1").setRider("U1").setReturnedAtMs(1774969199999L).build();
        String json = "{\"tenant\":\"A\",\"eventId\":\"E1\",\"rentalId\":\"R1\",\"rider\":\"U1\",\"returnedAt\":\"2026-03-31T14:59:59.999Z\"}";
        System.out.println("[같은 반납의 크기] JSON " + json.getBytes("UTF-8").length + "바이트, protobuf " + e.toByteArray().length + "바이트"); System.out.println();
        System.out.println("[받는 쪽이 다른 .proto로 읽으면]");
        System.out.println("  이름만 바꿈(tenant → city):  city=" + NameChanged.parseFrom(e.toByteArray()).getCity());
        var n = NumberReused.parseFrom(e.toByteArray()); System.out.println("  번호를 바꿔 씀(3번과 4번):   rider=" + n.getRider() + ", rental_id=" + n.getRentalId() + "  오류 없음"); System.out.println();
        var server = ServerBuilder.forPort(0).addService(new Rewards()).build().start(); var channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
        try {
            //#region client
            var rewards = RewardsGrpc.newBlockingStub(channel);
            var ok = rewards.withDeadlineAfter(2, TimeUnit.SECONDS).post(e);
            //#endregion
            System.out.println("[마감 시각] 2초 안에 부탁: " + ok.getResult() + ". 받는 쪽이 본 남은 시간 " + (left > 1000 && left <= 2000 ? "1초 넘게 남음" : left + "ms"));
            String got; try { rewards.withDeadlineAfter(300, TimeUnit.MILLISECONDS).post(e.toBuilder().setRentalId("SLOW").build()); got = "성공"; } catch (StatusRuntimeException x) { got = x.getStatus().getCode().name(); }
            Thread.sleep(300); System.out.println("[마감 시각] 0.3초 안에 부탁, 3초짜리 일: " + got + ". 받는 쪽이 멈춤: " + (cancelled.get() ? "예" : "아니요"));
        } finally { channel.shutdownNow(); server.shutdownNow(); }
    }
}
