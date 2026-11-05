import java.util.*;
import java.util.concurrent.*;

public class Quiz {
    static final ThreadLocal<String> USER = new ThreadLocal<>();

    static String leaky(String user) {
        if (user != null) USER.set(user);
        return String.valueOf(USER.get());
    }
    static String safe(String user) {
        try {
            if (user != null) USER.set(user);
            return String.valueOf(USER.get());
        } finally {
            USER.remove();
        }
    }
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        List<String> out = new ArrayList<>();
        for (String u : new String[] { "kim", null, "lee", null }) out.add(pool.submit(() -> leaky(u)).get());
        pool.submit(() -> USER.remove()).get();
        for (String u : new String[] { "kim", null, "lee", null }) out.add(pool.submit(() -> safe(u)).get());
        System.out.println(out);
        pool.shutdown();
    }
}
