import java.sql.*;
import java.util.*;

/**
 * 가상 잠금장치예요. 진짜 장비에는 연결하지 않아요. 승인 커밋, 명령 전달, 장치 실행, 확인 응답을 따로 기록하고,
 * 서버가 아는 것을 DB에 남겨서 서버가 꺼졌다 켜져도 이어서 확인해요.  T1~T7의 승인 규칙은 건드리지 않아요.
 */
public class LockDesk {
    enum Bad { 없음, 응답이_늦음, 응답이_두_번, 응답이_사라짐, 명령이_사라짐, 장치가_꺼짐 }
    static Connection c; static final List<String> story = new ArrayList<>();
    static void say(String who, String what) { story.add(who + ": " + what); }

    // region device
    /** 장치는 명령 번호를 기억해요. 같은 번호가 또 오면 모터를 다시 돌리지 않고 지난 결과를 답해요 */
    static class Device {
        String state = "잠김"; int motor = 0; boolean on = true; final Set<String> done = new LinkedHashSet<>();
        String run(String command) { if (done.add(command)) { state = "열림"; motor++; say("장치", command + " 실행, 모터 " + motor + "번째"); } else say("장치", command + "는 이미 한 명령. 모터는 그대로"); return state; }
    }
    // endregion

    // region wire
    /** 서버와 장치 사이의 전선이에요. 정한 순간에 한 번만 잃어버리거나 늦어져요. 답이 없으면 null */
    static Bad bad = Bad.없음; static String late;
    static String send(Device d, String command) throws SQLException {
        Bad now = bad; if (now != Bad.장치가_꺼짐) bad = Bad.없음;
        if (!d.on || now == Bad.장치가_꺼짐 || now == Bad.명령이_사라짐) { say("전선", command + " 명령이 닿지 않음"); return null; }
        String answer = d.run(command);
        switch (now) {
            case 응답이_사라짐 -> { say("전선", "장치의 답이 사라짐"); return null; }
            case 응답이_늦음 -> { say("전선", "장치의 답이 늦어짐"); late = command; return null; }
            case 응답이_두_번 -> { say("전선", "같은 답이 두 번 옴"); acked(command); }
            default -> { }
        }
        return answer;
    }
    // endregion

    // region desk
    /** 확인 응답. 두 번 와도 한 번만 바뀌어요 */
    static void acked(String command) throws SQLException {
        int n = Approve.run(c, """
                update lock_command set known = '확인됨'
                where command_id = ? and known <> '확인됨'""", command);
        say("서버", command + (n == 1 ? " 확인됨. 이제 주행 시작" : " 답이 또 왔지만 이미 확인됨. 바꾸지 않음"));
    }
    // region push
    /** 확인되지 않은 명령을 골라 같은 번호로 다시 보내요. 서버가 새로 켜져도 여기서 시작해요 */
    static void push(Device d) throws SQLException {
        for (List<String> w; (w = Approve.row(c, """
                select command_id, tries from lock_command
                where known in ('요청함', '모름')""")) != null; ) {
            String id = w.get(0); int tries = Integer.parseInt(w.get(1)) + 1;
            Approve.run(c, "update lock_command set tries = ? where command_id = ?", tries, id);   // 보내기 전에
            say("서버", id + " 보냄, " + tries + "번째");
            if (send(d, id) != null) { acked(id); continue; }
            String known = tries < 3 ? "모름" : "사람이 확인";
            Approve.run(c, "update lock_command set known = ? where command_id = ?", known, id);
            say("서버", "답이 없음. 열렸는지 " + (tries < 3 ? "모름" : "모른 채 3번. 보류하고 사람을 부름"));
        }
    }
    // endregion push
    // endregion

    static void scene(String title, Bad b, boolean crash) throws SQLException {
        Approve.run(c, "truncate lock_command"); story.clear(); bad = b; late = null; var d = new Device();
        Approve.run(c, "insert into lock_command values ('R1-open', '요청함', 0)"); say("서버", "승인 R1은 이미 커밋됨(HELD). 열기 명령을 DB에 적어 둠");
        if (crash) { Approve.run(c, "update lock_command set tries = 1"); send(d, "R1-open"); say("서버", "명령을 보내고 답을 받기 전에 꺼짐"); say("서버", "다시 켜짐. DB에서 '요청함'을 찾음"); }
        push(d);
        if (late != null) { say("전선", "늦은 답이 이제 도착"); acked(late); }
        if (b == Bad.장치가_꺼짐) {                                                    // 복구: 먼저 상태를 '읽고', 그다음에 정해요
            bad = Bad.없음; say("사람", "장치를 켜고 상태를 읽음: " + d.state + ", 실행한 명령 " + d.done);
            Approve.run(c, "update lock_command set known = '모름', tries = 0"); say("사람", "열린 적이 없으니 같은 번호로 다시 보내게 함"); push(d);
        }
        System.out.println("[" + title + "]"); story.forEach(s -> System.out.println("  " + s));
        System.out.println("  결과   서버가 아는 것: " + Approve.row(c, "select known from lock_command").get(0) + " / 장치: " + d.state + ", 모터 " + d.motor + "번\n");
    }

    public static void main(String[] args) throws Exception {
        c = Pebble.connect(); try (var s = c.createStatement()) { s.execute("set client_min_messages = warning; drop table if exists lock_command; create table lock_command (command_id text primary key, known text not null, tries int not null)"); }
        scene("정상", Bad.없음, false); scene("응답이 늦음", Bad.응답이_늦음, false); scene("응답이 두 번", Bad.응답이_두_번, false); scene("응답이 사라짐", Bad.응답이_사라짐, false);
        scene("명령이 사라짐", Bad.명령이_사라짐, false); scene("명령을 보낸 직후 서버가 꺼짐", Bad.없음, true); scene("장치가 꺼져 있음", Bad.장치가_꺼짐, false);
        System.exit(0);
    }
}
