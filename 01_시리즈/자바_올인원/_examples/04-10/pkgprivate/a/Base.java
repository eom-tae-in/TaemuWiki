package a;

public class Base {
    void hello() { System.out.println("  a.Base.hello (패키지 전용)"); }     // 다른 패키지에선 안 보임
    public void callHello() { hello(); }
}
