package lab;

import io.grpc.*;
import io.grpc.stub.*;
import java.util.*;
import java.util.concurrent.*;
import lab.proto.*;

/** 손님. 사용: Call <주소> <하는 일> [값]   하는 일: get 123, late 777, watch, record, talk, many 1000, count */
public class Call {
    static final long T0 = System.nanoTime();
    static void say(String s) { System.out.printf("%6.0fms  %s%n", (System.nanoTime() - T0) / 1e6, s); }

    public static void main(String[] a) throws Exception {
        String target = a[0], what = a[1]; long v = a.length > 2 && a[2].matches("\\d+") ? Long.parseLong(a[2]) : 0;
        var b = Grpc.newChannelBuilder(target, InsecureChannelCredentials.create());
        if (a.length > 3) b.defaultLoadBalancingPolicy(a[3]);                                     // pick_first(기본) 또는 round_robin
        ManagedChannel ch = b.build();
        var now = RideGrpc.newBlockingStub(ch); var later = RideGrpc.newStub(ch);
        now.getBike(BikeId.newBuilder().setId(1).build());                                        // 연결과 자바를 데워요
        say("연결됨");
        try {
            switch (what) {
                case "get" -> say(now.getBike(BikeId.newBuilder().setId(v).build()).toString().replaceAll("\\s+", " "));
                case "late" -> now.withDeadlineAfter(500, TimeUnit.MILLISECONDS).getBike(BikeId.newBuilder().setId(v).build());
                case "watch" -> now.watch(BikeId.newBuilder().setId(123).build()).forEachRemaining(p -> say("받음 " + p.getLat()));
                case "record" -> {
                    var done = new CountDownLatch(1);
                    var out = later.record(new Print<Summary>(done));
                    for (int i = 0; i < 1000; i++) out.onNext(Place.newBuilder().setLat(37.5).setLon(126.9).build());
                    out.onCompleted(); done.await();
                }
                case "talk" -> {
                    var done = new CountDownLatch(1);
                    var out = later.talk(new Print<Word>(done));
                    for (var w : List.of("안녕", "출발")) { say("보냄 " + w); out.onNext(Word.newBuilder().setText(w).build()); Thread.sleep(200); }
                    out.onCompleted(); done.await();
                }
                case "many" -> { for (int i = 0; i < v; i++) now.getBike(BikeId.newBuilder().setId(2).build()); say(v + "번 부름"); }
            }
        } catch (StatusRuntimeException e) { say(e.getStatus().getCode() + "  " + String.valueOf(e.getStatus().getDescription()).split("\\. ")[0]); }
        ch.shutdownNow().awaitTermination(1, TimeUnit.SECONDS);
    }

    record Print<T>(CountDownLatch done) implements StreamObserver<T> {
        public void onNext(T t) { say("받음 " + (t instanceof Word w ? w.getText() : t.toString().strip())); }
        public void onError(Throwable e) { say(e.toString()); done.countDown(); }
        public void onCompleted() { done.countDown(); }
    }
}
