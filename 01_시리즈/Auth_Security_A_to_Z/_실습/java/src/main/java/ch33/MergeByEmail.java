package ch33;

import static kit.Kit.*;

import java.util.*;

/** 밖에서 온 로그인을 우리 회원과 잇는 규칙 넷. 계정과 메일은 모두 연습용이에요. */
public class MergeByEmail {
    record Proof(String iss, String sub, String email, boolean verified) { }
    static final class Member { final String name, email; final boolean checked; final Set<String> links = new HashSet<>(); Member(String n, String e, boolean c) { name = n; email = e; checked = c; } }

    enum Rule {
        SAME("메일이 같으면"), VERIFIED("확인된 메일이면"), BOTH("양쪽 다 확인됐으면"), ASK("안 합침");
        final String word; Rule(String w) { word = w; }
        // #region rule
        boolean merges(Member m, Proof p) {
            return m.email.equals(p.email()) && switch (this) {
                case SAME -> true;
                case VERIFIED -> p.verified();            // 제공자가 확인
                case BOTH -> p.verified() && m.checked;   // 우리도 확인
                case ASK -> false;                        // 로그인해서 직접 이어요
            };
        }
        // #endregion
    }

    // #region login
    /** 이미 이어진 것이면 그 회원으로. 아니면 규칙에 따라 합치거나 새 회원. */
    static String login(List<Member> all, Proof p, Rule rule) {
        String key = p.iss() + "|" + p.sub();             // 발급자와 번호를 함께
        for (var m : all) if (m.links.contains(key)) return m.name;
        for (var m : all) if (rule.merges(m, p)) { m.links.add(key); return m.name; }
        return "새 회원";
    }
    // #endregion

    public static void main(String[] args) {
        int[] w = {36, 11, 11, 13, 10}; String mail = "u1@example.test", one = "https://one.example.test", two = "https://two.example.test";
        row(w, "합치는 규칙", "같으면", "확인되면", "양쪽 확인", "안 합침");
        line(w, "u1이 다른 단추로 로그인", r -> login(List.of(new Member("u1", mail, true)), new Proof(two, "88", mail, true), r).equals("u1") ? "편함" : "한 번 더");
        line(w, "메일을 확인 안 하는 제공자", r -> login(List.of(new Member("u1", mail, true)), new Proof(two, "66", mail, false), r).equals("u1") ? "뺏김" : "막힘");
        line(w, "도둑이 u1 메일로 먼저 가입", r -> login(List.of(new Member("도둑", mail, false)), new Proof(one, "17", mail, true), r).equals("도둑") ? "뺏김" : "막힘");
        line(w, "회사 메일을 새 직원이 물려받음", r -> login(List.of(new Member("u1", mail, true)), new Proof(two, "99", mail, true), r).equals("u1") ? "뺏김" : "막힘");
        var all = List.of(new Member("u1", mail, true)); login(all, new Proof(one, "17", mail, true), Rule.BOTH);
        int[] v = {44, 14}; say(""); row(v, "이어 둔 뒤 다시 로그인", "누구로"); row(v, "제공자에서 메일을 바꾼 u1", login(all, new Proof(one, "17", "new@example.test", true), Rule.ASK)); row(v, "다른 제공자의 같은 번호 17", login(all, new Proof(two, "17", "x@example.test", true), Rule.ASK));
    }
    static void line(int[] w, String what, java.util.function.Function<Rule, String> f) { row(w, what, f.apply(Rule.SAME), f.apply(Rule.VERIFIED), f.apply(Rule.BOTH), f.apply(Rule.ASK)); }
}
