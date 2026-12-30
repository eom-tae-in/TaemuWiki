package lab;

import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 앱과 DB 사이의 방화벽 흉내예요. 3307로 온 연결을 3306에 이어 주다가, 잊으라고 하면 그때까지의 연결을 말없이 삼켜요. */
class Wall {
    static final AtomicInteger age = new AtomicInteger();

    static void open() throws IOException {
        var door = new ServerSocket(3307);
        Thread.startVirtualThread(() -> {
            try {
                while (true) {
                    var in = door.accept();
                    var out = new Socket("127.0.0.1", 3306);
                    int born = age.get();
                    Thread.startVirtualThread(() -> carry(in, out, born));
                    Thread.startVirtualThread(() -> carry(out, in, born));
                }
            } catch (IOException e) { }
        });
    }

    /** 연결 기록을 모두 잊어요. 오래 쉰 연결에 방화벽이 하는 일이에요. */
    static void forget() { age.incrementAndGet(); }

    static void carry(Socket from, Socket to, int born) {
        var buffer = new byte[16_384];
        try {
            int n;
            while ((n = from.getInputStream().read(buffer)) > 0)
                if (born == age.get()) to.getOutputStream().write(buffer, 0, n);   // 잊은 연결이면 버리고, 알리지도 않아요
            if (born == age.get()) to.close();
        } catch (IOException e) { }
    }
}
