import java.lang.ref.WeakReference;
import java.util.*;

/** 닿을 수 있으면 남고, 닿을 수 없으면 치워져요. System.gc()는 부탁일 뿐이라 여러 번 확인해요. */
public class Reach {
    static class Bike { final byte[] load = new byte[1_000_000]; Bike friend; }
    static final Map<String, Bike> CACHE = new HashMap<>();

    static boolean gone(WeakReference<?> w) throws InterruptedException {
        for (int i = 0; i < 20 && w.get() != null; i++) { System.gc(); Thread.sleep(20); }
        return w.get() == null;
    }

    public static void main(String[] args) throws Exception {
        Bike kept = new Bike();
        var a = new WeakReference<>(kept);
        System.out.println("[1] 지역 변수가 가리키는 중      치워졌나? " + gone(a) + " (쓰는 중: " + kept.load.length + ")");
        kept = null;
        System.out.println("[2] 지역 변수를 비운 뒤          치워졌나? " + gone(a));

        Bike x = new Bike(), y = new Bike();
        x.friend = y; y.friend = x;
        var b = new WeakReference<>(x);
        x = y = null;
        System.out.println("[3] 둘이 서로만 가리킬 때        치워졌나? " + gone(b));

        CACHE.put("A/B17", new Bike());
        var c = new WeakReference<>(CACHE.get("A/B17"));
        System.out.println("[4] static 맵에 넣고 잊었을 때    치워졌나? " + gone(c));
        CACHE.remove("A/B17");
        System.out.println("[5] 맵에서 뺀 뒤                치워졌나? " + gone(c));
    }
}
