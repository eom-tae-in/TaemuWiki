import java.net.*;
import java.util.*;

/** 연결을 하나씩 열어 두고 "hi"를 기다려요.  Knock.java 주소 몇_개 */
class Knock {
    public static void main(String[] args) throws Exception {
        int connected = 0, greeted = 0, refused = 0; var open = new ArrayList<Socket>(); var why = new LinkedHashSet<String>();
        for (int i = 0; i < Integer.parseInt(args[1]) && refused < 2; i++) {             // 연결이 두 번 안 되면 그만해요
            var s = new Socket(); String step = "connect";
            try {
                s.connect(new InetSocketAddress(args[0], 8080), 1000); connected++; open.add(s);
                step = "read"; s.setSoTimeout(100); if (s.getInputStream().readNBytes(2).length == 2) greeted++;
            } catch (Exception e) { if (step.equals("connect")) refused++; why.add(step + "에서 " + e.getMessage()); }
        }
        System.out.printf("손님: 연결 %d개, 답 %d개, 오류 %s%n", connected, greeted, why.isEmpty() ? "없음" : why);
        System.exit(0);
    }
}
