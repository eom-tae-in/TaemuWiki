import java.util.*;

/**
 * CloudFront가 답을 얼마나 두고, 원본에 무엇을 보내는지 셈해 봐요. AWS에 가지 않고, 개발자 안내서의 표를 그대로 옮긴 것이에요.
 *   java Policy.java ttl      캐시 정책과 Cache-Control마다 CloudFront와 브라우저가 두는 시간
 *   java Policy.java request  캐시 정책과 원본 요청 정책마다 이름표와, 원본이 받는 헤더
 */
class Policy {
    record Ttl(String name, long min, long normal, long max) { }
    static final List<Ttl> TTL = List.of(new Ttl("CachingOptimized", 1, 86400, 31536000), new Ttl("CachingDisabled", 0, 0, 0),
        new Ttl("UseOriginCacheControlHeaders", 0, 0, 31536000));

    static String seconds(String cc, String name) {
        for (String p : cc.split(",\\s*")) if (p.startsWith(name + "=")) return p.substring(name.length() + 1);
        return null;
    }

    /** 최소, 기본, 최대와 원본의 헤더로 CloudFront가 두는 시간을 정해요. */
    static long edge(Ttl t, String cc) {
        String s = Optional.ofNullable(seconds(cc, "s-maxage")).orElse(seconds(cc, "max-age"));
        if (cc.matches(".*(no-store|no-cache|private).*")) return t.min;                  // 최소가 0보다 크면 이 말을 듣지 않아요
        return s == null ? Math.max(t.min, t.normal) : Math.min(Math.max(Long.parseLong(s), t.min), t.max);
    }

    static String browser(String cc) {
        if (cc.contains("no-store")) return "안 둠"; if (cc.contains("no-cache")) return "늘 물어봄";
        String s = seconds(cc, "max-age"); return s == null ? "마음대로" : say(Long.parseLong(s));
    }

    static String say(long s) { return s == 0 ? "안 둠" : s % 86400 == 0 ? s / 86400 + "일" : s % 60 == 0 ? s / 60 + "분" : s + "초"; }
    static String pad(String s, int w) { return s + " ".repeat(Math.max(1, w - s.codePoints().map(c -> c > 0x1100 ? 2 : 1).sum())); }

    public static void main(String[] args) {
        if (args[0].equals("ttl")) for (Ttl t : TTL) {
            System.out.println(t.name);
            for (String cc : List.of("(없음)", "max-age=600", "max-age=60, s-maxage=3600", "private, no-store"))
                System.out.println("  " + pad(cc, 28) + pad("CloudFront " + say(edge(t, cc)), 20) + "브라우저 " + browser(cc));
        }
        if (args[0].equals("request")) {
            var sent = new LinkedHashMap<String, String>(); sent.put("Host", "www.example.com"); sent.put("Authorization", "Bearer mina"); sent.put("Cookie", "SESSION=mina");
            sent.put("User-Agent", "Chrome"); sent.put("Accept-Language", "ko");
            show("CachingOptimized만", sent, Set.of(), false);
            show("CachingDisabled + AllViewer", sent, sent.keySet(), true);
            show("CachingDisabled + AllViewerExceptHostHeader", sent, sent.keySet(), false);
        }
    }

    /** 정책이 보내라고 한 것만 원본에 가요. 나머지는 지우거나 CloudFront의 값으로 바꿔요. */
    static void show(String name, Map<String, String> sent, Set<String> forward, boolean host) {
        System.out.println(name);
        for (var h : sent.entrySet()) {
            String v = h.getKey().equals("Host") ? (host ? h.getValue() : "원본의 이름") : forward.contains(h.getKey()) ? h.getValue() : h.getKey().equals("User-Agent") ? "Amazon CloudFront" : "(지워짐)";
            System.out.println("  " + pad(h.getKey(), 18) + v);
        }
    }
}
