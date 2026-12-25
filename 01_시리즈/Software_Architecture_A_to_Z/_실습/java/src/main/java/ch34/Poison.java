package ch34;

import static kit.Kit.*;

import java.util.ArrayList;
import java.util.List;

/** 열 건 가운데 세 번째는 몇 번을 보내도 실패해요. 전달기가 서른 번 일할 동안 무엇이 되나요? */
public class Poison {
    static class Job { final int id; int tries; String state = "대기"; Job(int id) { this.id = id; } }
    static boolean send(Job j) { return j.id != 3; }

    //#region policies
    static Job next(List<Job> jobs, String way) {
        var waiting = jobs.stream().filter(j -> j.state.equals("대기"));
        if (way.equals("앞에서부터")) return waiting.findFirst().orElse(null);
        return waiting.min((a, b) -> a.tries - b.tries).orElse(null);
    }
    static void after(Job j, boolean ok, String way) {
        j.tries++;
        if (ok) j.state = "보냄";
        else if (way.equals("다섯 번 뒤 격리") && j.tries >= 5) j.state = "격리";
    }
    //#endregion
    public static void main(String[] args) {
        int[] w = {26, 12, 20, 14}; row(w, "실패한 일을 다루는 법", "보낸 것", "3번에 쓴 횟수", "3번의 끝");
        for (String way : new String[]{"앞에서부터", "덜 해 본 것부터", "다섯 번 뒤 격리"}) {
            var jobs = new ArrayList<Job>(); for (int i = 1; i <= 10; i++) jobs.add(new Job(i));
            for (int i = 0; i < 30; i++) { var j = next(jobs, way); if (j == null) break; after(j, send(j), way); }
            row(w, way.equals("앞에서부터") ? "될 때까지 같은 것" : way.equals("덜 해 본 것부터") ? "뒤로 미루고 계속" : way, jobs.stream().filter(j -> j.state.equals("보냄")).count() + "건", jobs.get(2).tries + "번", jobs.get(2).state);
        }
    }
}
