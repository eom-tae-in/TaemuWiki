package ch51;

import static kit.Kit.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;

/** 추적 번호는 "한 번의 실행"을, 업무 키는 "한 건의 일"을 가리켜요. 다시 보내면 실행이 바뀌어요. */
public class TraceAndKey {
    //#region line
    record Line(String trace, String cause, String rentalId, String text) { }
    //#endregion
    static final List<Line> LOG = new ArrayList<>(); static int n;
    static String newTrace() { return "t%d".formatted(++n); }

    public static void main(String[] args) {
        String press = newTrace(); LOG.add(new Line(press, "-", "R1", "반납을 저장함, 보낼 일 E1을 적음")); 
        for (int i = 1; i <= 3; i++) { String t = newTrace(); LOG.add(new Line(t, press, "R1", i + "번째로 보냄")); LOG.add(new Line(t, press, "R1", i < 3 ? "보상이 답하지 않음" : "300점을 지급함")); }
        int[] w = {8, 10, 8, 34}; row(w, "추적", "시작한 곳", "반납", "적은 말"); LOG.forEach(l -> row(w, l.trace(), l.cause(), l.rentalId(), l.text()));
        say(""); int[] v = {34, 8, 20}; row(v, "찾는 말", "나온 줄", "지급까지 보이나요");
        for (var q : List.<Object[]>of(new Object[]{"trace = " + press, (Predicate<Line>) l -> l.trace().equals(press)}, new Object[]{"trace 또는 시작한 곳 = " + press, (Predicate<Line>) l -> l.trace().equals(press) || l.cause().equals(press)}, new Object[]{"반납 = R1", (Predicate<Line>) l -> l.rentalId().equals("R1")})) { @SuppressWarnings("unchecked") var hit = LOG.stream().filter((Predicate<Line>) q[1]).toList(); row(v, q[0], hit.size() + "줄", hit.stream().anyMatch(l -> l.text().contains("지급함")) ? "예" : "아니요"); }
        // 지표의 이름표에 무엇을 다느냐에 따라 저장할 줄기의 수가 달라져요
        var byRegion = new HashSet<String>(); var byRental = new HashSet<String>(); for (int i = 0; i < 100_000; i++) { String region = i % 2 == 0 ? "A" : "B"; String result = i % 100 < 2 ? "실패" : "성공"; byRegion.add(region + result); byRental.add(region + result + i); }
        say("\n반납 10만 건을 셀 때 지표의 줄기 수"); row(v, "이름표가 지역, 결과", "%,d".formatted(byRegion.size())); row(v, "이름표가 지역, 결과, 반납 번호", "%,d".formatted(byRental.size()));
    }
}
