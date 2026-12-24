import java.util.*;

/** 연습문제 18. 진료 예약을 볼 권한. 결함 넷을 요청 다섯 가지가 잡는지 표로 찍어요. */
public class AnswersPart5 {
    record User(String id, String role) {}
    record Booking(String patient, String doctor) {}
    record Answer(int status, int opened) {}               // 상태, 열람 기록 수

    interface Rule { Answer view(User who, Booking what); }

    static Answer done(boolean allowed) { return allowed ? new Answer(200, 1) : new Answer(403, 0); }

    static final Map<String, Rule> RULES = new LinkedHashMap<>();
    static {
        RULES.put("맞는 규칙", (u, b) -> u == null ? new Answer(401, 0) : done(u.id().equals(b.patient()) || u.id().equals(b.doctor())));
        RULES.put("로그인만 확인", (u, b) -> u == null ? new Answer(401, 0) : done(true));
        RULES.put("의사면 모두 허용", (u, b) -> u == null ? new Answer(401, 0) : done(u.id().equals(b.patient()) || u.role().equals("DOCTOR")));
        RULES.put("담당 의사를 빠뜨림", (u, b) -> u == null ? new Answer(401, 0) : done(u.id().equals(b.patient())));
        RULES.put("기록부터 남기고 거절", (u, b) -> {
            if (u == null) return new Answer(401, 0);
            boolean ok = u.id().equals(b.patient()) || u.id().equals(b.doctor());
            return new Answer(ok ? 200 : 403, 1);
        });
    }

    public static void main(String[] args) {
        Booking booking = new Booking("P1", "D1");
        Map<String, User> who = new LinkedHashMap<>();
        who.put("환자 P1", new User("P1", "PATIENT"));
        who.put("로그인 안 함", null);
        who.put("다른 환자 P2", new User("P2", "PATIENT"));
        who.put("담당 의사 D1", new User("D1", "DOCTOR"));
        who.put("다른 의사 D2", new User("D2", "DOCTOR"));
        Rule right = RULES.get("맞는 규칙");
        for (var rule : RULES.entrySet()) {
            System.out.print(rule.getKey() + ":");
            for (var u : who.entrySet()) {
                Answer want = right.view(u.getValue(), booking), got = rule.getValue().view(u.getValue(), booking);
                String mark = got.status() != want.status() ? "상태로 잡음" : got.opened() != want.opened() ? "기록까지 봐야 잡음" : "통과";
                System.out.print("  " + u.getKey() + "=" + got.status() + " " + mark);
            }
            System.out.println();
        }
    }
}
