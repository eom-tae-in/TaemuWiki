import java.lang.ref.Cleaner;
import java.util.ArrayList;
import java.util.List;

/**
 * 04-18 실습 — finalize는 언제 불릴지 모른다, 정답은 try-with-resources (+ 안전망 Cleaner)
 *   java FinalizeVsCleaner.java
 *   java --finalization=disabled FinalizeVsCleaner.java      ← JDK 18+: finalize 아예 안 불림
 */
public class FinalizeVsCleaner {
    static final List<Object> graveyard = new ArrayList<>();

    @SuppressWarnings("removal")
    static class OldResource {
        final int id;
        OldResource(int id) { this.id = id; }
        @Override protected void finalize() {
            System.out.println("    finalize #" + id + " (스레드: " + Thread.currentThread().getName() + ")");
            if (id == 2) graveyard.add(this);              // 부활! 다시 닿을 수 있게 됨
        }
    }

    static final Cleaner CLEANER = Cleaner.create();
    static final class NewResource implements AutoCloseable {
        private static final class State implements Runnable {   // 객체를 참조하지 않는 정리 동작
            final int id; boolean closed;
            State(int id) { this.id = id; }
            @Override public void run() { System.out.println("    정리 #" + id + (closed ? " (close로)" : " (Cleaner 안전망으로)")); }
        }
        private final State state;
        private final Cleaner.Cleanable cleanable;
        NewResource(int id) { state = new State(id); cleanable = CLEANER.register(this, state); }
        @Override public void close() { state.closed = true; cleanable.clean(); }   // 한 번만 실행됨
    }

    public static void main(String[] args) throws Exception {
        System.out.println("1) finalize: 객체를 버리고 GC 요청");
        for (int i = 1; i <= 3; i++) new OldResource(i);
        System.gc(); Thread.sleep(300);
        System.out.println("   부활한 객체 수 = " + graveyard.size());

        System.out.println("2) try-with-resources: 블록이 끝나는 즉시");
        try (NewResource r = new NewResource(10)) {
            System.out.println("    사용 중…");
        }
        System.out.println("3) close를 잊은 경우: GC가 돌면 Cleaner가 안전망으로");
        new NewResource(20);
        System.gc(); Thread.sleep(300);
        System.out.println("끝");
    }
}
