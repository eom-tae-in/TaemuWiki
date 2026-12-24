package ch25;

import io.lettuce.core.pubsub.RedisPubSubAdapter;
import lab.*;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

import static lab.Lab.*;

/** 만료 소식은 정한 시각에 오나요? 아무도 안 읽는 키가 많으면 얼마나 늦나요? */
public class LateNotice {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis("--notify-keyspace-events", "Ex")) {
            var late = new ConcurrentLinkedQueue<Long>(); var due = new long[1];
            var radio = lab.client().connectPubSub();
            radio.addListener(new RedisPubSubAdapter<>() { @Override public void message(String ch, String key) { late.add(System.currentTimeMillis() - due[0]); } });
            radio.sync().subscribe("__keyevent@0__:expired");
            for (int n : new int[]{1, 100_000, 400_000}) {
                late.clear();
                due[0] = System.currentTimeMillis() + 4000;
                var pipe = lab.connect(); pipe.setAutoFlushCommands(false); var a = pipe.async();
                for (int i = 0; i < n; i++) { a.set("lab05:n:" + i, "1", io.lettuce.core.SetArgs.Builder.pxAt(due[0])); if (i % 10_000 == 9_999) pipe.flushCommands(); }
                pipe.flushCommands(); a.ping().toCompletableFuture().orTimeout(1, java.util.concurrent.TimeUnit.MILLISECONDS).exceptionally(t -> null); pipe.flushCommands();
                for (int i = 0; i < 400 && late.size() < n; i++) pause(50);
                var s = new ArrayList<>(late); Collections.sort(s);
                say("같은 시각에 끝나는 키 %,7d개: 첫 소식 %,dms 뒤, 절반 %,dms, 마지막 %,dms, 받은 수 %,d", n, s.getFirst(), s.get(s.size() / 2), s.getLast(), s.size());
                pipe.close();
            }
        }
    }
}
