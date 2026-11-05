package ko;

import api.Greeter;

public class HelloKo implements Greeter {
    private final String suffix;
    private HelloKo(String suffix) { this.suffix = suffix; }          // public 생성자 없음
    public static Greeter provider() {                               // 모듈 공급자는 정적 provider()를 쓸 수 있어요
        System.out.println("     (HelloKo.provider() 호출)");
        return new HelloKo("요");
    }
    public String greet(String n) { return "안녕하세" + suffix + ", " + n; }
}
