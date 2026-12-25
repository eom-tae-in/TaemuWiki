package ch51;

import static kit.Kit.*;

import java.util.ArrayDeque;
import java.util.function.IntUnaryOperator;

/** 밀린 건수로 울리는 경보와 가장 오래된 일의 나이로 울리는 경보. 1분씩 넘기는 계산이에요. 실제 시간을 재지 않아요. */
public class AgeAlarm {
    /** in: 그 분에 들어온 수, out: 그 분에 처리할 수 있는 수, stuck: 맨 앞 하나가 계속 실패하는가 */
    record Scene(String name, IntUnaryOperator in, IntUnaryOperator out, boolean stuck) { }
    static final int COUNT = 100, AGE = 5;

    static String[] watch(Scene s) {
        var line = new ArrayDeque<Integer>(); Integer bad = null; int byCount = -1, byAge = -1, most = 0, oldest = 0;
        for (int now = 0; now < 240; now++) {
            for (int i = 0; i < s.in.applyAsInt(now); i++) line.add(now);
            if (s.stuck && bad == null) bad = line.poll();
            for (int i = 0; i < s.out.applyAsInt(now) && !line.isEmpty(); i++) line.poll();
            //#region alarm
            int count = line.size() + (bad == null ? 0 : 1);
            int born = bad != null ? bad : line.isEmpty() ? now : line.peek();
            int age = now - born;                       // 가장 오래 기다린 일의 나이
            if (byCount < 0 && count > COUNT) byCount = now;
            if (byAge < 0 && age > AGE) byAge = now;
            //#endregion
            most = Math.max(most, count); oldest = Math.max(oldest, age);
        }
        return new String[]{most + "건", oldest + "분", byCount < 0 ? "안 울림" : byCount + "분", byAge < 0 ? "안 울림" : byAge + "분"};
    }
    public static void main(String[] args) {
        int[] w = {36, 10, 12, 12, 12}; row(w, "장면(4시간)", "최대 건수", "최대 나이", "건수 경보", "나이 경보");
        for (var s : new Scene[]{new Scene("낮에 전달이 멈춤(분마다 60건)", t -> 60, t -> 0, false), new Scene("새벽에 전달이 멈춤(5분에 1건)", t -> t % 5 == 0 ? 1 : 0, t -> 0, false), new Scene("행사 끝에 300건이 몰림(전달은 정상)", t -> t == 10 ? 300 : 20, t -> 120, false), new Scene("한 건만 계속 실패함", t -> 20, t -> 120, true), new Scene("반납 저장부터 멈춤", t -> 0, t -> 120, false)}) { var r = watch(s); row(w, s.name(), r[0], r[1], r[2], r[3]); }
    }
}
