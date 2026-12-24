package demo;

import org.slf4j.*;

public class Inject {
    public static void main(String[] a) {
        MDC.put("req", "r-7");
        String user = "kim\n09:00:00 INFO auth - 관리자 admin 로그인 \"성공\"";
        LoggerFactory.getLogger("auth").atWarn().setMessage("로그인 실패: 사용자 {}").addArgument(user).addKeyValue("tries", 3).log();
    }
}
