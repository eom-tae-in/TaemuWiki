package en;

import api.*;

@Lang("en")
public class HelloEn implements Greeter {
    public HelloEn() { System.out.println("     (HelloEn 객체 생성)"); }
    public String greet(String n) { return "Hello, " + n; }
}
