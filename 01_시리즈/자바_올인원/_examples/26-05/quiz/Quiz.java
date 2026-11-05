import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

/** 26-05 퀴즈 2: 출력 예측 — Flow의 request(n)과 버퍼, offer의 버림. 전달은 같은 스레드에서 바로(Runnable::run). */
public class Quiz {
    public static void main(String[] args) {
        System.out.println(new SubmissionPublisher<Integer>(Runnable::run, 3).getMaxBufferCapacity() + " " + Flow.defaultBufferSize());

        List<String> log = new ArrayList<>();
        Flow.Subscription[] sub = new Flow.Subscription[1];
        SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(Runnable::run, 2);
        pub.subscribe(new Flow.Subscriber<>() {
            public void onSubscribe(Flow.Subscription s) { sub[0] = s; s.request(1); }
            public void onNext(Integer i) { log.add("n" + i); }
            public void onError(Throwable t) { log.add("e"); }
            public void onComplete() { log.add("c"); }
        });
        for (int i = 1; i <= 5; i++) pub.offer(i, (s, item) -> { log.add("drop" + item); return false; });
        System.out.println(log);

        log.clear();
        sub[0].request(10);
        pub.close();
        System.out.println(log);
    }
}
