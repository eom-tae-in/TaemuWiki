package ch35;

import static kit.Kit.*;

import java.util.*;

/** 제공자마다 다른 답을 같은 모양으로 바꿔요. 답은 공개 문서의 칸 이름만 본떠 지어낸 거예요. */
public class Adapters {
    // #region contract
    /** 업무 쪽이 아는 것은 이 셋뿐이에요. 제공자 이름은 나오지 않아요. */
    record Person(String iss, String sub, Mail mail) { }
    enum Mail { 확인됨, 확인_안됨, 모름, 없음 }

    interface Social {
        /** 돌아온 답을 확인하고 사람을 알려 줘요. 확인 못 하면 Refused. */
        Person who(Map<String, Object> answer);
        /** 제공자에게 연결을 끊어 달라고 해요. 끊겼는지 알려 줘요. */
        boolean unlink(String sub);
    }
    // #endregion
    static final class Refused extends RuntimeException { Refused(String m) { super(m); } }

    // #region oidc
    /** ID 토큰을 주는 제공자. 이름과 확인 방법만 다르고 나머지는 같아요. */
    record Oidc(String iss, String client) implements Social {
        public Person who(Map<String, Object> a) {
            if (a.containsKey("error")) throw new Refused("취소");
            if (!iss.equals(a.get("iss"))) throw new Refused("발급자가 다름");
            if (!client.equals(a.get("aud"))) throw new Refused("받을 앱이 다름");
            Object ok = a.get("email_verified");
            return new Person(iss, (String) a.get("sub"),
                    a.get("email") == null ? Mail.없음 : ok == null ? Mail.모름
                    : ok.equals(true) ? Mail.확인됨 : Mail.확인_안됨);
        }
        public boolean unlink(String sub) { return true; }
    }
    // #endregion

    // #region profile
    /** 프로필 주소만 주는 제공자. 토큰이 우리 앱 것인지 따로 봐요. */
    record Profile(String iss, String client) implements Social {
        public Person who(Map<String, Object> a) {
            if (a.containsKey("error")) throw new Refused("취소");
            if (!client.equals(a.get("token_app")))
                throw new Refused("받을 앱이 다름");
            var in = (Map<?, ?>) a.get("response");        // 한 겹 안에 있어요
            return new Person(iss, String.valueOf(in.get("id")),
                    in.get("email") == null ? Mail.없음 : Mail.모름);
        }
        public boolean unlink(String sub) { return true; }
    }
    // #endregion

    // #region tangled
    /** 제공자 차이를 if로 푼 코드. 새 제공자는 맨 아래로 흘러가요. */
    static Person tangled(String provider, Map<String, Object> a) {
        if (provider.equals("one") && !"app-1".equals(a.get("aud")))
            throw new Refused("받을 앱이 다름");
        if (provider.equals("two")) {
            var in = (Map<?, ?>) a.get("response");
            return new Person(provider, String.valueOf(in.get("id")), Mail.모름);
        }
        return new Person(provider, (String) a.get("sub"),
                Boolean.FALSE.equals(a.get("email_verified"))
                        ? Mail.확인_안됨 : Mail.확인됨);     // 칸이 없으면?
    }
    // #endregion

    static final String ONE = "https://one.example.test", TWO = "https://two.example.test", NEW = "https://new.example.test";
    static Map<String, Object> oidc(String iss, String aud, Object... more) { var m = new LinkedHashMap<String, Object>(Map.of("iss", iss, "aud", aud, "sub", "17")); for (int i = 0; i < more.length; i += 2) m.put((String) more[i], more[i + 1]); return m; }
    static Map<String, Object> profile(String app) { return Map.of("token_app", app, "response", Map.of("id", 9017, "email", "a@example.test")); }

    static String run(java.util.function.Supplier<Person> f) { try { var p = f.get(); return p.sub() + ", 메일 " + p.mail().name().replace('_', ' '); } catch (Refused e) { return "거절: " + e.getMessage(); } catch (RuntimeException e) { return "터짐: " + e.getClass().getSimpleName(); } }

    public static void main(String[] args) {
        var one = new Oidc(ONE, "app-1"); var two = new Profile(TWO, "app-2"); var fresh = new Oidc(NEW, "app-3"); int[] w = {28, 26, 26};
        row(w, "돌아온 답", "1번(ID 토큰)", "2번(프로필만)");
        row(w, "제대로 온 답", run(() -> one.who(oidc(ONE, "app-1", "email", "a@example.test", "email_verified", true))), run(() -> two.who(profile("app-2"))));
        row(w, "다른 앱이 받은 답", run(() -> one.who(oidc(ONE, "fun-game"))), run(() -> two.who(profile("fun-game"))));
        row(w, "취소", run(() -> one.who(Map.of("error", "access_denied"))), run(() -> two.who(Map.of("error", "access_denied"))));

        say(""); int[] v = {28, 26, 26}; row(v, "3번 제공자를 더한 날", "if로 푼 코드", "같은 계약");
        row(v, "제대로 온 답(메일 없음)", run(() -> tangled("new", oidc(NEW, "app-3"))), run(() -> fresh.who(oidc(NEW, "app-3"))));
        row(v, "다른 앱이 받은 답", run(() -> tangled("new", oidc(NEW, "fun-game"))), run(() -> fresh.who(oidc(NEW, "fun-game"))));
        row(v, "취소", run(() -> tangled("new", Map.of("error", "access_denied"))), run(() -> fresh.who(Map.of("error", "access_denied"))));
    }
}
