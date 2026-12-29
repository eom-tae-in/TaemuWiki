#!/bin/bash
# 컨테이너 안에서 작은 서버를 띄우고, 같은 실행 하나를 여러 관점의 이름으로 불러 본다.
cat > /tmp/Hello.java <<'J'
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
public class Hello {
    public static void main(String[] a) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress(8080), 0);
        s.createContext("/", ex -> { ex.sendResponseHeaders(200, 3); ex.getResponseBody().write("ok\n".getBytes()); ex.close(); });
        s.start();
    }
}
J
ask() { exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET / HTTP/1.0\r\n\r\n' >&3 && tail -1 <&3; }
echo "1) 프로그램   : /tmp/Hello.java, $(wc -c < /tmp/Hello.java)바이트 파일 (아직 아무것도 실행되지 않음)"
java /tmp/Hello.java & PID=$!
for i in $(seq 50); do (ask) >/dev/null 2>&1 && break; sleep 0.2; done
echo "2) 프로세스   : PID $PID, 이름 $(cat /proc/$PID/comm)"
echo "3) 스레드     : $(ls /proc/$PID/task | wc -l)개"
echo "4) 서버 역할  : 8080번 포트에서 기다리는 소켓 $(cat /proc/net/tcp /proc/net/tcp6 2>/dev/null | awk '$2 ~ /:1F90$/ && $4 == "0A"' | wc -l)개"
echo "5) 호스트 이름: $(hostname) (컨테이너가 자기 것으로 보는 이름)"
echo "6) 응답       : $(ask)"
kill $PID
