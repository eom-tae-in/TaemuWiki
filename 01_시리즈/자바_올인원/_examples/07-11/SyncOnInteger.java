/** 래퍼 객체로 잠그면? (javac -Xlint:synchronization, java -XX:DiagnoseSyncOnValueBasedClasses=2) */
public class SyncOnInteger {
    static final Integer LOCK = 42;
    public static void main(String[] args) {
        synchronized (LOCK) {                 // 캐시된 42는 JVM 전체가 공유하는 객체!
            System.out.println("잠금 안");
        }
    }
}
