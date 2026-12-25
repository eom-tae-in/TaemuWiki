package ch53;

import static kit.Kit.*;

import java.util.function.BooleanSupplier;

/** 요청 한 건이 도는 사이에 스위치가 바뀌면 무슨 일이 생기는지, 바뀌는 때를 모두 넣어 봐요. */
public class FlagMidway {
    static boolean on; static int tick, flipAt, paid;
    static boolean flag() { if (tick++ == flipAt) on = !on; return on; }

    //#region twice
    /** 쓸 때마다 스위치를 봐요. */
    static void askTwice() {
        if (!flag()) paid++;           // 옛 길: 반납하면서 지급해요
        // … 반납 저장 …
        if (flag()) paid++;            // 새 길: 뒤에서 지급해요
    }
    //#endregion
    //#region once
    /** 처음에 한 번 보고, 그 답을 끝까지 들고 가요. */
    static void askOnce() {
        boolean useNew = flag();
        if (!useNew) paid++;
        // … 반납 저장 …
        if (useNew) paid++;
    }
    //#endregion
    static String run(boolean start, int at, Runnable work) { on = start; tick = 0; flipAt = at; paid = 0; work.run(); return paid + "번"; }
    public static void main(String[] args) {
        int[] w = {40, 18, 18}; row(w, "스위치가 바뀐 때", "두 번 보면", "한 번 보면");
        row(w, "안 바뀜", run(false, 9, FlagMidway::askTwice), run(false, 9, FlagMidway::askOnce)); row(w, "반납을 저장하는 사이에 켬", run(false, 1, FlagMidway::askTwice), run(false, 1, FlagMidway::askOnce)); row(w, "반납을 저장하는 사이에 끔", run(true, 1, FlagMidway::askTwice), run(true, 1, FlagMidway::askOnce));
        say("\n스위치가 1, 3, 5, 10개일 때 켜고 끄는 조합: %s", java.util.stream.IntStream.of(1, 3, 5, 10).mapToObj(n -> "%,d".formatted(1 << n)).toList());
    }
}
