package kit;

import java.util.ArrayList;
import java.util.List;

/** 브라우저 실험이 부르는 서버. 첫 인자는 설정 클래스, 나머지는 이름=값. https=이름,이름을 적으면 HTTPS로 켜요. 표준 입력이 닫히면 꺼져요. */
public class Serve {
    public static void main(String[] args) throws Exception {
        var props = new ArrayList<String>();
        for (String a : List.of(args).subList(1, args.length)) {
            if (!a.startsWith("https=")) { props.add(a); continue; }
            var store = Tls.ca("AS Lab CA").issue(a.substring(6), 1);
            props.addAll(List.of("server.ssl.key-store=" + store, "server.ssl.key-store-password=" + Tls.PASSWORD, "server.ssl.key-store-type=PKCS12"));
        }
        try (var server = Web.start(Class.forName(args[0]), props.toArray(String[]::new))) {
            Kit.say("READY %d", server.port()); while (System.in.read() >= 0) { }
        }
        System.exit(0);
    }
}
