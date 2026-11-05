import java.util.*;
import java.util.concurrent.Flow.*;

public class Quiz {
    /** 1..n을 요청받은 만큼만 같은 스레드에서 보내는 아주 작은 발행자 */
    static Publisher<Integer> range(int n) {
        return sub -> sub.onSubscribe(new Subscription() {
            int next = 1; long demand; boolean emitting, done;
            public void request(long k) {
                demand += k;
                if (emitting) return;                     // onNext 안에서 다시 request하면 바깥 반복문이 이어서 보냄
                emitting = true;
                while (demand > 0 && next <= n) { demand--; sub.onNext(next++); }
                if (next > n && !done) { done = true; sub.onComplete(); }
                emitting = false;
            }
            public void cancel() { next = n + 1; done = true; }
        });
    }

    public static void main(String[] args) {
        List<String> log = new ArrayList<>();
        range(5).subscribe(new Subscriber<>() {
            Subscription s; int got;
            public void onSubscribe(Subscription s) { this.s = s; log.add("S"); log.add("r2"); s.request(2); }
            public void onNext(Integer x) {
                log.add(String.valueOf(x));
                if (++got % 2 == 0) { log.add("r2"); s.request(2); }
            }
            public void onError(Throwable t) { log.add("E"); }
            public void onComplete() { log.add("C"); }
        });
        System.out.println(String.join(" ", log));
    }
}
