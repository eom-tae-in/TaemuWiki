package bad;

import api.*;

/** 인자 없는 public 생성자가 없는 공급자 */
public class NoDefaultCtor implements Greeter {
    public NoDefaultCtor(String prefix) { }
    public String greet(String n) { return n; }
}
