import java.util.*;

/**
 * 풀은 힙에 있고, 아무도 안 쓰는 풀 문자열은 GC가 치워요.
 *   java -cp out PoolGc keep      (실행 중 다른 터미널에서: jcmd <pid> VM.stringtable)
 *   java -cp out PoolGc drop
 */
public class PoolGc {
    public static void main(String[] args) throws Exception {
        boolean keep = args[0].equals("keep");
        List<String> holder = new ArrayList<>();
        for (int i = 0; i < 1_000_000; i++) {
            String s = ("id-" + i).intern();          // 백만 개를 풀에 넣기
            if (keep) holder.add(s);
        }
        System.gc();
        System.out.println((keep ? "붙잡고 있음: " + holder.size() : "놓아 줌")
                + " — pid " + ProcessHandle.current().pid() + ", 10초 동안 jcmd로 확인해 보세요");
        Thread.sleep(10_000);
        System.out.println(holder.size());           // 끝까지 holder를 살려 두기
    }
}
