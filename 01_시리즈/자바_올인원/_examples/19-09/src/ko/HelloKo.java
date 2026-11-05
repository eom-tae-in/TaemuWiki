package ko;

import api.*;

@Lang("ko")
public class HelloKo implements Greeter {
    public HelloKo() { System.out.println("     (HelloKo 객체 생성)"); }
    public String greet(String n) { return "안녕, " + n; }
}
