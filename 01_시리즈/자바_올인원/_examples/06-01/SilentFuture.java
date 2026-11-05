import java.util.concurrent.*;

/** 예외도 "아무도 안 보면" 조용해질 수 있어요: ExecutorService.submit의 함정 */
public class SilentFuture {
    public static void main(String[] args) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            pool.execute(() -> { throw new IllegalStateException("execute로 던짐"); });   // 스레드의 기본 처리기가 출력
            Future<?> f = pool.submit(() -> { throw new IllegalStateException("submit으로 던짐"); });
            Thread.sleep(300);
            System.out.println("submit 쪽 예외는 출력됐나요? → 아니요. Future 안에 갇혀 있어요");
            try { f.get(); }
            catch (ExecutionException e) { System.out.println("f.get()을 불러야 보여요 → " + e.getCause()); }
        }
        System.out.println("프로세스는 정상 종료(exit 0)");
    }
}
