package ch16.script;

import static kit.Kit.*;

import java.sql.Connection;

/** 요청 하나에 절차 하나. 위에서 아래로 읽으면 끝나요. */
public class Scripts {
    //#region script
    /** 이용자의 반납. */
    public static int close(Connection db, String rental, int minutes) {
        String pass = one(db, "SELECT pass FROM ride WHERE id = ?", rental);
        int free = pass.equals("YEAR") ? 60 : 30;           // 정기권은 60분 무료
        int over = Math.max(0, minutes - free);
        int fee = (over + 9) / 10 * 100;                    // 10분마다 100원, 올림
        write(db, "UPDATE ride SET fee = ? WHERE id = ?", fee, rental);
        return fee;
    }
    //#endregion

    /** 반납 전에 보여 주는 예상 요금. 정기권 규칙이 생기기 전에 만들었어요. */
    public static int preview(Connection db, String rental, int minutes) {
        int over = Math.max(0, minutes - 30);
        return (over + 9) / 10 * 100;
    }

    /** 관리자의 강제 반납. */
    public static int closeByAdmin(Connection db, String rental, int minutes) {
        String pass = one(db, "SELECT pass FROM ride WHERE id = ?", rental);
        int over = Math.max(0, minutes - (pass.equals("YEAR") ? 60 : 30));
        int fee = (over + 9) / 10 * 100;
        write(db, "UPDATE ride SET fee = ? WHERE id = ?", fee, rental);
        return fee;
    }
}
