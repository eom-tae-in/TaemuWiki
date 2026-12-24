package bike.race;

import bike.approval.*;

import java.util.*;
import java.util.concurrent.*;

/** 두 작업자를 돌리고 결과를 하나도 버리지 않아요. */
public class Two {
    public interface Work { Approval call() throws Exception; }

    // #region run
    /** 둘 다 끝나야 돌아와요. 승인도, 거절도, 뜻밖의 오류도 글자로 모아요. */
    public static List<String> run(Work first, Work second) throws Exception {
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> told(first));
            var b = workers.submit(() -> told(second));
            return List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        }
    }
    public static String run1(Work work) { return told(work); }
    static String told(Work work) {
        try {
            Approval a = work.call();
            return "승인 " + a.number() + " " + a.bikeNumber() + "@" + a.heldVersion();
        } catch (Refused r) {
            return "거절 " + r.code;
        } catch (Throwable t) {
            return "오류 " + root(t).getClass().getSimpleName();
        }
    }
    // #endregion
    static Throwable root(Throwable t) { while (t.getCause() != null && t.getCause() != t) t = t.getCause(); return t; }

    public static long count(List<String> told, String start) { return told.stream().filter(s -> s.startsWith(start)).count(); }
}
