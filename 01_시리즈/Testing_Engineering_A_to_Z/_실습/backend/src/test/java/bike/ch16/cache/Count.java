package bike.ch16.cache;

import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.core.*;
import org.springframework.test.context.cache.*;

/** 같은 JVM에서 클래스를 차례로 돌리며 스프링 캐시의 적중과 실패를 세요. */
public class Count {
    public static void main(String[] args) throws Exception {
        var field = DefaultCacheAwareContextLoaderDelegate.class.getDeclaredField("defaultContextCache");
        field.setAccessible(true);
        var cache = (ContextCache) field.get(null);
        for (String name : args) {
            int before = cache.getMissCount();
            var request = LauncherDiscoveryRequestBuilder.request().selectors(DiscoverySelectors.selectClass(Class.forName("bike.ch16.cache.CacheTests$" + name))).build();
            long t = System.nanoTime();
            LauncherFactory.create().execute(request);
            System.out.printf("%s: %s, %.1f초%n", name, cache.getMissCount() > before ? "새로 켬" : "다시 씀", (System.nanoTime() - t) / 1e9);
        }
        System.out.println("켠 횟수 " + cache.getMissCount() + ", 남아 있는 컨텍스트 " + cache.size());
        System.exit(0);
    }
}
