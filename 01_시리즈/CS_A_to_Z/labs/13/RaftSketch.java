import java.util.*;

/** 합의의 뼈대만 옮긴 모형이에요. 임기마다 한 표, 과반수, 최신 기록을 가진 후보만 당선. 실제 제품에 쓰면 안 돼요. */
public class RaftSketch {
    record Entry(int term, String command) {}

    static class Server {
        final int id; int term = 0, votedFor = -1, committed = 0; List<Entry> log = new ArrayList<>();
        Server(int id) { this.id = id; }

        // region vote
        boolean vote(int candidate, int candidateTerm, int lastTerm, int lastIndex) {
            if (candidateTerm < term) return false;                                    // 지난 임기의 후보
            if (candidateTerm > term) { term = candidateTerm; votedFor = -1; }         // 새 임기면 표를 새로 받아요
            int myTerm = log.isEmpty() ? 0 : log.getLast().term();
            boolean upToDate = lastTerm > myTerm || lastTerm == myTerm && lastIndex >= log.size();
            if (votedFor != -1 && votedFor != candidate || !upToDate) return false;    // 한 임기에 한 표
            votedFor = candidate;
            return true;
        }
        // endregion
    }

    static final Server[] S = new Server[5];
    static Set<Integer> side(int... ids) { Set<Integer> s = new TreeSet<>(); for (int i : ids) s.add(i); return s; }
    static String names(Collection<Integer> ids) { return ids.toString(); }

    static boolean elect(int c, Set<Integer> reachable) {
        Server me = S[c];
        int term = me.term + 1, last = me.log.isEmpty() ? 0 : me.log.getLast().term();
        int votes = 0;
        for (int i : reachable) if (S[i].vote(c, term, last, me.log.size())) votes++;
        System.out.printf("  %d번이 임기 %d 후보: %d표 / 5 → %s%n", c, term, votes, votes >= 3 ? "당선" : "낙선");
        return votes >= 3;
    }

    // region replicate
    static void write(int leader, String command, Set<Integer> reachable) {
        Server l = S[leader];
        l.log.add(new Entry(l.term, command));
        int copies = 0;
        for (int i : reachable) {
            if (S[i].term > l.term) { System.out.printf("  %d번: 내 임기 %d는 지났음. 리더에서 물러남%n", leader, l.term); return; }
            S[i].term = l.term;
            S[i].log = new ArrayList<>(l.log);                                         // 리더의 기록에 맞춰요
            copies++;
        }
        boolean ok = copies >= 3;                                                      // 5대의 과반수
        if (ok) for (int i : reachable) S[i].committed = l.log.size();
        System.out.printf("  %d번(임기 %d)이 \"%s\" → %d대에 복사 → %s%n", leader, l.term, command, copies, ok ? "확정" : "확정 못 함. 답을 주지 않음");
    }
    // endregion

    static void show() {
        for (Server s : S) System.out.printf("    %d번 임기 %d, 확정된 것 %s%s%n", s.id, s.term,
            s.log.subList(0, s.committed).stream().map(Entry::command).toList(),
            s.log.size() > s.committed ? ", 확정 안 된 것 " + s.log.subList(s.committed, s.log.size()).stream().map(Entry::command).toList() : "");
    }

    public static void main(String[] args) {
        for (int i = 0; i < 5; i++) S[i] = new Server(i);
        Set<Integer> all = side(0, 1, 2, 3, 4), small = side(0, 1), big = side(2, 3, 4);
        System.out.println("[평소]"); elect(0, all); write(0, "B17=U1", all);
        System.out.println("[망이 " + names(small) + "과 " + names(big) + "로 갈라짐]");
        write(0, "B18=U3", small);
        elect(2, big); write(2, "B18=U2", big);
        System.out.println("  지금 상태:"); show();
        System.out.println("[망이 다시 이어짐]");
        write(0, "B19=U4", all);
        write(2, "B20=U5", all);
        System.out.println("  최종:"); show();
        System.out.println("[뒤처진 서버는 당선되지 못함] 3번의 기록을 옛것으로 되돌리고 후보로");
        S[3].log = new ArrayList<>(S[3].log.subList(0, 1)); S[3].committed = 1;
        elect(3, all);
    }
}
