/** 셧다운 훅: JVM이 정상 종료될 때 실행돼요 */
public class Shutdown {
    public static void main(String[] args) {
        Runtime rt = Runtime.getRuntime();
        rt.addShutdownHook(new Thread(() -> System.out.println("🧹 셧다운 훅 2: 리소스 정리"), "cleanup-2"));
        rt.addShutdownHook(new Thread(() -> System.out.println("🧹 셧다운 훅 1: 로그 플러시"), "cleanup-1"));

        System.out.println("메모리: 사용 가능 프로세서 " + rt.availableProcessors()
                + ", 최대 힙 " + rt.maxMemory() / 1024 / 1024 + "MB"
                + ", 전체 " + rt.totalMemory() / 1024 / 1024 + "MB, 여유 " + rt.freeMemory() / 1024 / 1024 + "MB");

        if (args.length > 0 && args[0].equals("halt")) {
            System.out.println("Runtime.halt(1): 훅을 건너뛰고 즉시 종료");
            Runtime.getRuntime().halt(1);              // 훅이 실행되지 않아요
        }
        System.out.println("main 끝 → 이제 셧다운 훅들이 (순서 보장 없이) 실행돼요");
    }
}
