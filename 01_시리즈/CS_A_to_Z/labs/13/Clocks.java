import java.util.*;

/** 서버 세 대가 같은 승인에 대해 남긴 기록을, 벽시계와 논리 시계로 각각 줄 세워 봐요. 시계 오차는 일부러 넣은 값이에요. */
public class Clocks {
    record Event(String node, String what, int realMs, int wallMs, int lamport, int[] vector) {}

    static class Node {
        final String name; final int index, skewMs;                 // 이 컴퓨터의 벽시계가 틀린 정도
        int lamport; final int[] vector = new int[3];
        Node(String name, int index, int skewMs) { this.name = name; this.index = index; this.skewMs = skewMs; }

        // region rules
        Event act(String what, int realMs, Event cause) {           // cause: 이 일을 일으킨 메시지. 없으면 null
            if (cause != null) {
                lamport = Math.max(lamport, cause.lamport());
                for (int i = 0; i < 3; i++) vector[i] = Math.max(vector[i], cause.vector()[i]);
            }
            lamport++;
            vector[index]++;
            return new Event(name, what, realMs, realMs + skewMs, lamport, vector.clone());
        }
        // endregion
    }

    static String relation(Event a, Event b) {
        boolean le = true, ge = true;
        for (int i = 0; i < 3; i++) { le &= a.vector()[i] <= b.vector()[i]; ge &= a.vector()[i] >= b.vector()[i]; }
        return le ? "앞이 먼저" : ge ? "뒤가 먼저" : "서로 모름(동시)";
    }

    public static void main(String[] args) {
        Node server = new Node("승인 서버", 0, 0), device = new Node("장치 서버", 1, -120), stats = new Node("통계 서버", 2, +40);
        Event commit = server.act("승인 커밋", 0, null);
        Event open = device.act("잠금 열림", 30, commit);           // 승인 때문에 일어난 일인데 시계가 120ms 느려요
        Event report = stats.act("집계 시작", 35, null);            // 승인과 아무 상관이 없는 일
        Event ack = server.act("열림 확인 받음", 60, open);
        List<Event> all = new ArrayList<>(List.of(commit, open, report, ack));

        System.out.println("벽시계로 줄 세우기");
        all.sort(Comparator.comparingInt(Event::wallMs));
        for (Event e : all) System.out.printf("  %4dms  %s: %s%n", e.wallMs(), e.node(), e.what());
        System.out.println("램포트 시계로 줄 세우기");
        all.sort(Comparator.comparingInt(Event::lamport).thenComparing(Event::node));
        for (Event e : all) System.out.printf("  %d  %s: %s%n", e.lamport(), e.node(), e.what());
        System.out.println("벡터 시계로 두 일의 관계 묻기");
        for (Event[] p : new Event[][] {{commit, open}, {open, ack}, {commit, report}, {open, report}})
            System.out.printf("  %s %s / %s %s → %s%n", p[0].what(), Arrays.toString(p[0].vector()), p[1].what(), Arrays.toString(p[1].vector()), relation(p[0], p[1]));
    }
}
