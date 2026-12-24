package bike.view;

import bike.Bike;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/** 서버들이 함께 쓰는 Redis의 표시용 사본. 옛 버전은 guard.lua가 막아요. */
@Component
public class SharedCache {
    private final StringRedisTemplate redis; private final RedisScript<String> guard;
    public SharedCache(StringRedisTemplate redis) {
        this.redis = redis;
        var s = new DefaultRedisScript<String>(); s.setLocation(new ClassPathResource("guard.lua")); s.setResultType(String.class);
        this.guard = s;
    }
    static String rev(String tenant, String bike)  { return "lab05:{" + tenant + ":" + bike + "}:rev"; }
    static String snap(String tenant, String bike) { return "lab05:{" + tenant + ":" + bike + "}:snap"; }
    public static String channel(String tenant) { return "lab05:tenant:" + tenant; }

    // #region changed
    /** 원본이 바뀐 것이 확정된 뒤에 불러요. 여러 번, 뒤섞여 불러도 옛 버전은 못 이겨요. */
    public String changed(Bike b) {
        String said = call(b, "advance");
        if (said.equals("NEED_REBUILD")) said = call(b, "seed");
        call(b, "fill", b.state());
        redis.convertAndSend(channel(b.tenant()), b.id() + " " + b.version());
        return said;
    }
    // #endregion

    /** 조회가 원본에서 읽은 것을 저장해요. 옛것이면 STALE, 버전 기억이 없으면 NEED_REBUILD예요. */
    public String fill(Bike b) { return call(b, "fill", b.state()); }

    /** 버전 기억이 없을 때 원본의 버전을 심어요. 심은 다음에는 원본을 한 번 더 읽어 changed로 따라잡아요(17장). */
    public void seed(Bike b) { call(b, "seed"); }

    /** 두 키를 함께 읽고, 버전이 맞을 때만 적중으로 쳐요. */
    public Bike read(String tenant, String bike) {
        var two = redis.opsForValue().multiGet(List.of(rev(tenant, bike), snap(tenant, bike)));
        if (two == null || two.get(0) == null || two.get(1) == null || !two.get(1).startsWith(two.get(0) + ":")) return null;
        String[] p = two.get(1).split(":", 2);
        return new Bike(tenant, bike, Integer.parseInt(p[0]), p[1]);
    }

    private String call(Bike b, String op, String... more) {
        Object[] args = new Object[2 + more.length];
        args[0] = op; args[1] = "" + b.version(); System.arraycopy(more, 0, args, 2, more.length);
        return redis.execute(guard, List.of(rev(b.tenant(), b.id()), snap(b.tenant(), b.id())), args);
    }
}
