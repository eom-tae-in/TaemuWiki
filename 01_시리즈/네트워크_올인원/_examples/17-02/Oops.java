import java.net.*;

/** oops.c와 같은 상황을 자바로 내요. 커널의 오류가 어떤 예외가 되는지 봐요 */
class Oops {
    interface Work { void run() throws Exception; }
    static void say(String what, Work w) {
        try { w.run(); System.out.println(what + ": 성공"); }
        catch (Exception e) { System.out.println(what + ": " + e.getClass().getSimpleName() + ", " + e.getMessage()); }
    }
    public static void main(String[] args) throws Exception {
        say("듣는 곳이 없는데 연결", () -> new Socket("127.0.0.1", 8080));
        var door = new ServerSocket(8080);
        say("이미 쓰는 포트를 열기", () -> new ServerSocket(8080));
        var mina = new Socket("127.0.0.1", 8080); door.accept().close(); Thread.sleep(100);
        say("닫은 상대에게 첫 번째 쓰기", () -> mina.getOutputStream().write('h')); Thread.sleep(100);
        say("닫은 상대에게 두 번째 쓰기", () -> mina.getOutputStream().write('h'));
        var jun = new Socket("127.0.0.1", 8080); var guest = door.accept(); jun.getOutputStream().write('h'); Thread.sleep(100);
        guest.close(); Thread.sleep(100);
        say("안 읽고 닫은 상대에게서 읽기", () -> System.out.print("(" + jun.getInputStream().read() + ") "));
    }
}
