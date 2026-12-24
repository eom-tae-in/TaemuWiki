import java.util.*;
import java.util.concurrent.*;

/** 스레드에 이름표를 붙여 두면, 풀에서는 다음 손님이 그 이름표를 달고 있어요. */
public class WhoAmI {
    static final ThreadLocal<String> USER = new ThreadLocal<>();

    // #region leak
    static String handleLeaky(String user) {
        if (user != null) USER.set(user);              // 로그인한 요청이면 이름표를 달아요
        return "지금 회원: " + USER.get();             // 떼지 않아요
    }
    static String handleClean(String user) {
        try {
            if (user != null) USER.set(user);
            return "지금 회원: " + USER.get();
        } finally {
            USER.remove();                             // 끝나면 꼭 떼요
        }
    }
    // #endregion
    // #region carry
    static <T> Callable<T> carrying(Callable<T> task) {
        String user = USER.get();                      // 맡기는 쪽 스레드에서 읽어 두고
        return () -> {
            USER.set(user);                            // 일하는 스레드에 달아 줘요
            try { return task.call(); } finally { USER.remove(); }
        };
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newFixedThreadPool(1)) {
            pool.submit(() -> handleLeaky("A")).get();
            System.out.println("A 다음에 온 로그인 안 한 요청, 떼지 않음: " + pool.submit(() -> handleLeaky(null)).get());
            pool.submit(USER::remove).get();
            pool.submit(() -> handleClean("A")).get();
            System.out.println("A 다음에 온 로그인 안 한 요청, 끝나면 뗌: " + pool.submit(() -> handleClean(null)).get());
            USER.set("B");
            System.out.println("B가 다른 스레드에 일을 맡김: 회원 " + pool.submit(() -> USER.get()).get());
            System.out.println("B가 이름표를 옮겨 달고 맡김: 회원 " + pool.submit(carrying(() -> USER.get())).get());
        }
    }
}
