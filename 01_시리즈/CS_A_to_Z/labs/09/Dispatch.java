import java.util.*;

/** 메시지가 메서드를 찾는 과정이에요. 모양은 컴파일할 때, 실제 메서드는 실행할 때 정해져요. */
public class Dispatch {
    // region code
    static class Notifier      { String send(Object to) { return "기본(Object)"; } }
    static class Sms extends Notifier {
        @Override String send(Object to) { return "문자(Object)"; }
        String send(String phone)        { return "문자(String)"; }
    }
    static class BadKey {
        final String id; BadKey(String id) { this.id = id; }
        public boolean equals(BadKey other) { return id.equals(other.id); }   // 재정의가 아니라 새 메서드
    }
    // endregion

    public static void main(String[] args) {
        Notifier n = new Sms();
        Sms s = new Sms();
        System.out.println("n.send(\"010\")          " + n.send("010"));
        System.out.println("s.send(\"010\")          " + s.send("010"));
        System.out.println("s.send((Object)\"010\")  " + s.send((Object) "010"));
        BadKey a = new BadKey("B17"), b = new BadKey("B17");
        System.out.println("a.equals(b)            " + a.equals(b));
        System.out.println("List.of(a).contains(b) " + List.of(a).contains(b));
    }
}
