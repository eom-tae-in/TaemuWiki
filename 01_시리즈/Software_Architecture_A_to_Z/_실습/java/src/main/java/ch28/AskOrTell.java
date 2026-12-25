package ch28;

import static kit.Kit.*;

import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.support.GenericApplicationContext;

/** 같은 "자물쇠 풀기"를 명령으로 부탁할 때와 이벤트로 알릴 때, 받는 쪽의 수를 바꿔 봐요. */
public class AskOrTell {
    //#region two
    /** 명령: 한 곳이 책임지고 되는지 안 되는지 답해요. */
    interface UnlockBike { String unlock(String bike); }

    /** 이벤트의 모양을 했지만 속은 부탁이에요. */
    record PleaseUnlock(String bike) { }
    //#endregion
    static final List<String> opened = new ArrayList<>();

    static GenericApplicationContext withReceivers(int n) {
        var c = new GenericApplicationContext();
        for (int i = 1; i <= n; i++) {
            String who = "자물쇠" + i;
            c.registerBean(who, UnlockBike.class, () -> bike -> { opened.add(who); return "열림"; });
            c.registerBean(who + "듣기", ApplicationListener.class, () -> e -> { if (e instanceof PayloadApplicationEvent<?> p && p.getPayload() instanceof PleaseUnlock) opened.add(who); });
        }
        c.refresh(); return c;
    }

    public static void main(String[] args) {
        int[] w = {12, 44, 30}; row(w, "맡은 곳", "명령으로 부탁하면", "이벤트로 부탁하면");
        for (int n = 0; n <= 2; n++) try (var c = withReceivers(n)) {
            opened.clear(); String a = attempt(() -> c.getBean(UnlockBike.class).unlock("B17"));
            a = a.startsWith("실패") ? "시작할 때 오류 " + a.replaceFirst("실패: (\\w+).*", "$1").replace("NoSuchBeanDefinitionException", "NoSuchBean").replace("NoUniqueBeanDefinitionException", "NoUniqueBean") : a + " (" + opened.size() + "번)";
            opened.clear(); c.publishEvent(new PleaseUnlock("B17"));
            row(w, n + "곳", a, "오류 없음 (" + opened.size() + "번 열림)");
        }
    }
}
