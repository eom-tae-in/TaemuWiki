package lab;

import io.grpc.*;
import io.grpc.stub.*;
import lab.proto.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.grpc.server.service.GrpcService;

@SpringBootApplication
public class RideApp {
    public static void main(String[] args) { SpringApplication.run(RideApp.class, args); }
}

/** .proto에서 만들어진 RideImplBase를 채워요. 주소도 JSON도 없고, 함수 네 개뿐이에요. */
@GrpcService
class RideService extends RideGrpc.RideImplBase {
    @Override public void getBike(BikeId ask, StreamObserver<Bike> out) {
        if (ask.getId() == 2) System.out.println("받음");                   // 몇 번 받았는지 세는 자전거
        if (ask.getId() == 777) { slow(out, true); return; }              // 일부러 느린 자전거. 손님이 떠났는지 살펴요
        if (ask.getId() == 778) { slow(out, false); return; }             // 느리고, 살피지도 않아요
        if (ask.getId() > 200) { out.onError(Status.NOT_FOUND.withDescription("no bike " + ask.getId()).asException()); return; }
        out.onNext(Bike.newBuilder().setId(ask.getId()).setPlace("마포").setBattery(80).build());
        out.onCompleted();
    }

    void slow(StreamObserver<Bike> out, boolean look) {                    // 0.1초짜리 일 20개
        var left = Context.current().getDeadline();
        System.out.println("일을 시작, 남은 시간 " + (left == null ? "모름" : left.timeRemaining(java.util.concurrent.TimeUnit.MILLISECONDS) + "ms"));
        for (int i = 1; i <= 20; i++) {
            if (look && Context.current().isCancelled()) { System.out.println("손님이 떠나서 " + i + "번째에서 그만둠"); return; }
            try { Thread.sleep(100); } catch (InterruptedException e) { return; }
        }
        System.out.println("20개를 모두 끝냄. 손님은 " + (Context.current().isCancelled() ? "이미 떠남" : "기다리는 중"));
        if (!Context.current().isCancelled()) { out.onNext(Bike.newBuilder().setId(777).build()); out.onCompleted(); }
    }

    @Override public void watch(BikeId ask, StreamObserver<Place> out) {
        for (int i = 0; i < 3; i++) {
            out.onNext(Place.newBuilder().setLat(37.55 + i / 1000.0).setLon(126.91).build());
            try { Thread.sleep(300); } catch (InterruptedException e) { return; }
        }
        out.onCompleted();
    }

    @Override public StreamObserver<Place> record(StreamObserver<Summary> out) {
        return new StreamObserver<>() {
            int n;
            public void onNext(Place p) { n++; }
            public void onError(Throwable t) { }
            public void onCompleted() { out.onNext(Summary.newBuilder().setPoints(n).build()); out.onCompleted(); }
        };
    }

    @Override public StreamObserver<Word> talk(StreamObserver<Word> out) {
        return new StreamObserver<>() {
            public void onNext(Word w) { out.onNext(Word.newBuilder().setText(w.getText() + "?").build()); }
            public void onError(Throwable t) { }
            public void onCompleted() { out.onCompleted(); }
        };
    }
}
