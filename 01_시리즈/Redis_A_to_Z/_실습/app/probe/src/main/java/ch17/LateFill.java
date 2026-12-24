package ch17;

import lab.*;

import static lab.Lab.*;

/** 원본을 고친 다음에 캐시를 지워도, 먼저 지워도 옛값이 남을 수 있어요. 순서를 고정해서 재현해요. */
public class LateFill {
    static final String KEY = "lab05:{A:B17}:naive";

    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd17", 4); var lab = Lab.redis()) {
            var bikes = new Bikes(db); var redis = lab.cmd();

            say("고친 다음에 지우기");
            var seen = bikes.read("A", "B17");                    // 조회가 원본에서 7을 읽고 멈춰요
            check(1, bikes.approve("A", "B17", 7), "승인");        // 승인이 끝나 원본은 8
            long gone = redis.del(KEY);                           // 무효화
            redis.setex(KEY, 30, seen.toString());                // 멈췄던 조회가 이어서 저장해요
            say("   지운 키 %d개, 원본 %s, 캐시 %s", gone, bikes.read("A", "B17"), redis.get(KEY));

            say("먼저 지우고 고치기");
            redis.setex(KEY, 30, "7:AVAILABLE");
            redis.del(KEY);                                       // 먼저 지웠어요
            seen = bikes.read("A", "B18");                        // 아직 안 고친 원본을 다른 조회가 읽고
            redis.setex(KEY, 30, seen.toString());                // 바로 채워요
            check(1, bikes.approve("A", "B18", 7), "승인");        // 그다음에 원본이 8이 돼요
            say("   원본 %s, 캐시 %s", bikes.read("A", "B18"), redis.get(KEY));

            say("옛 화면을 보고 승인을 눌러도");
            say("   원본이 바꾼 행: %d", bikes.approve("A", "B17", 7));
            check(0, bikes.approve("A", "B17", 7), "두 번째 승인은 없어요");
        }
    }
}
