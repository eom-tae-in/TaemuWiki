package en;

import api.Greeter;

public class HelloEn implements Greeter {
    public HelloEn() { System.out.println("     (HelloEn 생성자 호출)"); }
    public String greet(String n) { return "Hello, " + n; }
}
