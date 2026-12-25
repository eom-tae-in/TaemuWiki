package ch29;

import static kit.Kit.*;

import java.sql.Connection;

/** "지금 열려 있나요?"를 묻고 대여를 저장하기까지 사이에 지역이 정지돼요. */
public class StillOpen {
    static Connection region, rental;   // 지역 업무의 DB와 대여의 DB는 따로예요
    static boolean open() { return one(region, "SELECT open FROM region").equals("TRUE"); }
    static void stop() { write(region, "UPDATE region SET open=FALSE, version=version+1"); }

    //#region trust
    /** 물어본 답을 그대로 믿어요. */
    static String trust(Runnable between) {
        if (!open()) return "거절";
        between.run();                       // 이 사이에 정지될 수 있어요
        start("RIDING"); return "시작";
    }
    //#endregion
    //#region again
    /** 저장하기 직전에 한 번 더 물어요. */
    static String askAgain(Runnable between, Runnable afterAgain) {
        if (!open()) return "거절";
        between.run();
        if (!open()) return "거절";
        afterAgain.run();                    // 틈이 좁아졌을 뿐 남아 있어요
        start("RIDING"); return "시작";
    }
    //#endregion
    //#region permit
    /** 지역 업무가 허락표를 줘요. 정지 전에 받은 표는 30초 동안 인정돼요. */
    static String permit(Runnable between, int laterSeconds) {
        int got = write(region, """
                INSERT INTO permit SELECT 'P1', 30 FROM region WHERE open""");
        if (got == 0) return "거절";
        between.run();
        if (laterSeconds > 30) return "거절(표가 만료)";
        start("RIDING"); return "시작(표 P1)";
    }
    //#endregion
    //#region confirm
    /** 먼저 시작하고, 지역 업무가 나중에 확인해요. */
    static String startThenConfirm(Runnable between) {
        start("CHECKING");
        between.run();
        if (open()) { state("RIDING"); return "시작"; }
        state("CANCELLED"); return "시작했다가 취소";
    }
    //#endregion
    static void start(String s) { write(rental, "INSERT INTO rental VALUES('R1', ?)", s); }
    static void state(String s) { write(rental, "UPDATE rental SET state=?", s); }
    static void clean() { sql(region, "DROP ALL OBJECTS", "CREATE TABLE region(open BOOLEAN, version INT)", "INSERT INTO region VALUES(TRUE, 1)", "CREATE TABLE permit(id VARCHAR(9), seconds INT)"); sql(rental, "DROP ALL OBJECTS", "CREATE TABLE rental(id VARCHAR(9), state VARCHAR(20))"); }
    static String run(java.util.function.Supplier<String> work) { clean(); return work.get(); }

    public static void main(String[] args) {
        region = h2("ch29a"); rental = h2("ch29b"); Runnable no = () -> { }, stop = StillOpen::stop;
        int[] w = {24, 18, 22, 22}; row(w, "정하는 방법", "정지가 먼저", "묻고 나서 정지", "확인 뒤 저장 직전 정지");
        row(w, "답을 믿기", run(() -> { stop(); return trust(no); }), run(() -> trust(stop)) + " ← 틀림", run(() -> trust(stop)) + " ← 틀림");
        row(w, "저장 직전에 다시 묻기", run(() -> { stop(); return askAgain(no, no); }), run(() -> askAgain(stop, no)), run(() -> askAgain(no, stop)) + " ← 틀림");
        row(w, "허락표 받기(30초)", run(() -> { stop(); return permit(no, 1); }), run(() -> permit(stop, 5)), run(() -> permit(stop, 29)));
        row(w, "시작하고 나중에 확인", run(() -> { stop(); return startThenConfirm(no); }), run(() -> startThenConfirm(stop)), run(() -> startThenConfirm(stop)));
        say(""); say("허락표를 받고 40초 뒤에 저장하면: " + run(() -> permit(stop, 40)));
    }
}
