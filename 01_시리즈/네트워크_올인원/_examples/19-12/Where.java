import java.nio.charset.StandardCharsets;

/** 라이더의 위치를 10분 동안 보내요. 40초 달리고(1초에 5m) 20초 멈추기를 되풀이해요.  java Where.java */
class Where {
    static final int SECS = 600, HEADER = 66;                                   // 이더넷 14 + IP 20 + TCP 32
    static boolean moving(int s) { return s % 60 < 40; }
    public static void main(String[] a) {
        String full = "{\"riderId\":\"r-1024\",\"latitude\":37.566535123,\"longitude\":126.977969456,\"speed\":5.0,\"heading\":92,\"timestamp\":\"2026-12-24T11:40:05.123Z\"}";
        String tiny = "{\"r\":1024,\"p\":[37.56654,126.97797],\"t\":1798112405}";
        int every = SECS, smart = 0; double gone = 0; int last = 0;
        for (int s = 0; s < SECS; s++) { if (moving(s)) gone += 5; if (s == 0 || gone >= 10 || s - last >= 15) { smart++; gone = 0; last = s; } }
        show("1초마다, 긴 JSON", every, bytes(full)); show("1초마다, 짧은 JSON", every, bytes(tiny));
        show("움직이면, 짧은 JSON", smart, bytes(tiny)); show("움직이면, 이진 16바이트", smart, 16);
    }
    static int bytes(String s) { return s.getBytes(StandardCharsets.UTF_8).length; }
    static void show(String how, int times, int size) { System.out.printf("%s: %d번 × (%d + %d)바이트 = %.1fKB%n", how, times, size, HEADER, times * (size + HEADER) / 1e3); }
}
