import java.util.*;

/** 기한이 있는 락을 쥔 채 멈췄다가 깨어난 쪽이 무엇을 망치는지 봐요. 시간은 우리가 정하는 가짜 시계예요. */
public class Fence {
    static int now = 0;                                                       // 초

    static class LockService {
        String owner; int until, token = 32;
        int acquire(String who, int seconds) {
            if (owner != null && now < until) return -1;                      // 아직 남의 것
            owner = who; until = now + seconds;
            return ++token;                                                   // 얻을 때마다 커지는 번호
        }
    }

    static class Store {
        final boolean checkToken; int highest = 0; String value = "비어 있음";
        Store(boolean checkToken) { this.checkToken = checkToken; }
        // region fence
        String write(int token, String v) {
            if (checkToken && token < highest) return "거절: " + token + " < " + highest;
            highest = Math.max(highest, token);
            value = v;
            return "씀";
        }
        // endregion
    }

    public static void main(String[] args) {
        for (boolean check : new boolean[] {false, true}) {
            now = 0;
            LockService lock = new LockService(); Store store = new Store(check);
            System.out.println(check ? "[번호를 확인하는 저장소]" : "[락만 믿는 저장소]");
            int t1 = lock.acquire("서버1", 10);
            System.out.println("  0초  서버1이 락을 얻음, 번호 " + t1 + ". 기한은 10초. 그리고 GC로 멈춤");
            now = 12;
            int t2 = lock.acquire("서버2", 10);
            System.out.println("  12초 기한이 지나 서버2가 락을 얻음, 번호 " + t2 + " → " + store.write(t2, "U2가 확보"));
            now = 15;
            System.out.println("  15초 서버1이 깨어남. 자기가 아직 락을 쥔 줄 알고 → " + store.write(t1, "U1이 확보"));
            System.out.println("  최종 값: " + store.value);
        }
    }
}
