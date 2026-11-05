/**
 * StackOverflowError: 깊이는 스택 크기(-Xss)와 프레임 크기에 따라 달라져요.
 *   java -cp out Stack
 *   java -Xss256k -cp out Stack
 *   java -Xss4m -cp out Stack
 */
public class Stack {
    static int depth;

    static void small() { depth++; small(); }

    static void big(long a, long b, long c, long d) {      // 매개변수·지역 변수가 많은 프레임
        long e = a + 1, f = b + 1, g = c + 1, h = d + 1;
        depth++;
        big(e, f, g, h);
    }

    static int measure(Runnable r) {
        depth = 0;
        try { r.run(); } catch (StackOverflowError e) { /* 깊이만 기록 */ }
        return depth;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("작은 프레임 깊이: " + measure(Stack::small));
        System.out.println("큰 프레임 깊이:   " + measure(() -> big(1, 2, 3, 4)));

        // 잡고 나면 스택은 이미 되감겨 있어서 계속 실행할 수 있어요
        System.out.println("다시 한 번:       " + measure(Stack::small));

        // 새 스레드는 스택 크기를 직접 정할 수 있어요(힌트일 뿐, 플랫폼이 무시할 수도)
        int[] inThread = new int[1];
        Thread t = new Thread(null, () -> inThread[0] = measure(Stack::small), "deep", 64L * 1024 * 1024);
        t.start(); t.join();
        System.out.println("64MB 스레드 깊이: " + inThread[0]);

        // 재귀를 쓴 적이 없는데도 나는 경우: 서로를 가리키는 객체의 toString/hashCode
        Member m = new Member("태인"); Team team = new Team("자바팀");
        m.team = team; team.leader = m;
        try { System.out.println(m); }
        catch (StackOverflowError e) { System.out.println("순환 toString: " + e.getClass().getSimpleName()); }

        java.util.List<Object> self = new java.util.ArrayList<>();
        self.add(self);
        System.out.println("자기 포함 리스트 toString: " + self);      // JDK가 특별 처리
        try { self.hashCode(); }
        catch (StackOverflowError e) { System.out.println("자기 포함 리스트 hashCode: " + e.getClass().getSimpleName()); }

        // 스택 트레이스는 최대 1024 프레임만 기록(MaxJavaStackTraceDepth)
        try { small(); } catch (StackOverflowError e) {
            System.out.println("트레이스 길이:    " + e.getStackTrace().length + ", 메시지: " + e.getMessage());
        }
    }

    static class Member {
        final String name; Team team;
        Member(String name) { this.name = name; }
        @Override public String toString() { return "Member[" + name + ", team=" + team + "]"; }
    }
    static class Team {
        final String name; Member leader;
        Team(String name) { this.name = name; }
        @Override public String toString() { return "Team[" + name + ", leader=" + leader + "]"; }
    }
}
