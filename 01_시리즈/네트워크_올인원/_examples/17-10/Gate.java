import java.net.*;
import java.util.*;
import java.util.concurrent.locks.LockSupport;

/** 손님을 받아 "hi"라고 답하고 연결을 계속 열어 둬요.  Gate.java quick|asleep|threads  */
class Gate {
    static final List<Socket> open = new ArrayList<>();
    public static void main(String[] args) throws Exception {
        try (var door = new ServerSocket(8080, 100_000)) {                      // 줄을 10만으로 부탁해요. 커널이 깎아요
            if (args[0].equals("asleep")) LockSupport.park();                  // 문만 열고 손님을 안 데려가요
            boolean told = false;
            while (true) {
                try {
                    Socket s = door.accept(); open.add(s);
                    if (args[0].equals("threads")) Thread.ofPlatform().start(() -> { hi(s); LockSupport.park(); });
                    else hi(s);
                } catch (Throwable e) {                                        // 죽지 않고 계속 해 봐요. 톰캣도 그래요
                    if (!told) System.out.println("서버: 손님 " + open.size() + "명에서 " + e); told = true; Thread.sleep(50);
                }
            }
        }
    }
    static void hi(Socket s) { try { s.getOutputStream().write("hi".getBytes()); } catch (Exception e) { System.out.println(e); } }
}
