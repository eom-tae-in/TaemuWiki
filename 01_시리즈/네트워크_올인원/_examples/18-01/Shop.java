import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** 손으로 만든 HTTP 서버. 손님을 누가 맡는지만 바꿔요.  Shop.java one|pool|each|virtual */
class Shop {
    public static void main(String[] args) throws Exception {
        Executor staff = switch (args[0]) {
            case "one" -> Runnable::run;                                    // 문지기가 직접 맡아요
            case "pool" -> Executors.newFixedThreadPool(2);                 // 직원 둘
            case "each" -> job -> Thread.ofPlatform().start(job);           // 손님마다 새 직원
            default -> Executors.newVirtualThreadPerTaskExecutor();         // 손님마다 가상 스레드
        };
        try (var door = new ServerSocket(8080)) {
            while (true) { Socket guest = door.accept(); staff.execute(() -> serve(guest)); }
        }
    }
    static void serve(Socket guest) {
        try (guest) {
            var in = new BufferedReader(new InputStreamReader(guest.getInputStream()));
            String first = in.readLine();                                   // 말할 때까지 여기서 멈춰요
            if (first == null) return;                                      // 말없이 끊은 손님
            while (!in.readLine().isEmpty()) { }                            // 빈 줄까지가 머리글이에요
            byte[] body = ("you asked: " + first + "\n").getBytes();
            var out = new BufferedOutputStream(guest.getOutputStream());
            out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n").getBytes());
            out.write(body);
            out.flush();                                                    // 모아 둔 것을 진짜로 내보내요
        } catch (IOException | NullPointerException e) { System.out.println("손님이 끊었어요: " + e); }
    }
}
