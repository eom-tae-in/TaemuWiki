import java.lang.invoke.MethodHandles;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * OutOfMemoryError의 여러 얼굴.
 *   java -Xmx64m -cp out Oom heap
 *   java -Xmx64m -cp out Oom array
 *   java -XX:MaxMetaspaceSize=32m -cp out Oom meta
 *   java -XX:MaxDirectMemorySize=16m -cp out Oom direct
 *   java -Xmx64m -cp out Oom recover
 */
public class Oom {
    public static void main(String[] args) throws Throwable {
        switch (args[0]) {
            case "heap" -> {                       // ① 힙이 꽉 참
                List<long[]> keep = new ArrayList<>();
                while (true) keep.add(new long[1024 * 1024]);   // 8MB씩 붙잡기
            }
            case "array" -> {                      // ② 힙과 무관하게 "너무 큰 배열"
                int[] huge = new int[Integer.MAX_VALUE];
                System.out.println(huge.length);
            }
            case "meta" -> {                       // ③ 클래스 메타데이터 공간(Metaspace)
                byte[] bytes = Oom.class.getClassLoader()
                        .getResourceAsStream("Oom$Template.class").readAllBytes();
                List<Object> keep = new ArrayList<>();
                int n = 0;
                try {
                    while (true) {
                        // 같은 바이트코드를 숨은 클래스로 계속 정의 → 클래스 메타데이터가 계속 늘어남
                        var lookup = MethodHandles.lookup().defineHiddenClass(bytes, false);
                        keep.add(lookup.lookupClass());       // 붙잡아 두니 언로드도 안 됨
                        n++;
                    }
                } catch (OutOfMemoryError e) {
                    keep = null;                              // 놓아야 출력(문자열 연결)도 가능
                    System.gc();
                    System.out.println("잡음: " + e.getMessage() + ", 정의한 클래스 수: " + n);
                    System.out.println("던진 곳: " + e.getStackTrace()[0]);
                }
            }
            case "direct" -> {                     // ④ 힙 밖 다이렉트 버퍼
                List<ByteBuffer> keep = new ArrayList<>();
                while (true) keep.add(ByteBuffer.allocateDirect(1024 * 1024));
            }
            case "recover" -> {                    // ⑤ OOM을 잡으면 살아날까?
                List<long[]> keep = new ArrayList<>();
                try {
                    while (true) keep.add(new long[1024 * 1024]);
                } catch (OutOfMemoryError e) {
                    int held = keep.size();
                    keep = null;                    // 붙잡은 걸 놓아야 다시 쓸 수 있어요
                    System.out.println("잡음: " + e.getMessage() + " (붙잡은 블록 " + held + "개)");
                }
                long[] again = new long[1024 * 1024];
                System.out.println("놓은 뒤 다시 할당: " + again.length);
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    static class Template { int x; void m() {} }
}
