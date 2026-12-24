package ch14;

import lab.Lab;

import static lab.Lab.*;

/** 연결 하나를 두 요청이 함께 쓰면, 남의 MULTI 안에 내 명령이 들어가요. */
public class SharedLink {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            // #region shared
            var shared = lab.connect().sync();                 // 두 요청이 함께 쓰는 연결
            shared.multi();                                    // 요청 1: 묶음을 시작
            String answer = shared.set("lab05:{A:S2}:left", "5");   // 요청 2: 상관없는 저장
            shared.discard();                                  // 요청 1: 묶음을 취소
            // #endregion
            say("요청 2가 받은 답: %s", answer);
            say("요청 2가 저장한 값: %s", lab.cmd().get("lab05:{A:S2}:left"));
            check(null, lab.cmd().get("lab05:{A:S2}:left"), "함께 취소됐어요");
        }
    }
}
