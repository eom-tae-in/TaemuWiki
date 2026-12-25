package ch08;

import static kit.Kit.*;

/** 두 지역에 같은 번호 B17이 있어요. 지도로 찾고 대여로 확보하는 길에서 지역을 놓치면. */
public class SameNumber {
    public static void main(String[] args) throws Exception {
        try (var db = h2("ch08")) {
            sql(db, "CREATE TABLE bike(tenant VARCHAR(4), bike VARCHAR(9), held_by VARCHAR(9), PRIMARY KEY(tenant, bike))", "INSERT INTO bike VALUES('A','B17',NULL),('B','B17',NULL)");
            say("지도: B17을 번호로만 찾으면 %d대, 지역 A까지 넣으면 %d대", rows(db, "SELECT * FROM bike WHERE bike='B17'").size(), rows(db, "SELECT * FROM bike WHERE tenant='A' AND bike='B17'").size());
            int wrong = write(db, "UPDATE bike SET held_by='U1' WHERE bike=? AND held_by IS NULL", "B17");
            say("승인(지역을 빠뜨림): 바뀐 줄 %d → %s", wrong, rows(db, "SELECT tenant, held_by FROM bike ORDER BY tenant"));
            sql(db, "UPDATE bike SET held_by=NULL");
            //#region hold
            // tenant는 요청의 값이 아니라 로그인한 이용자의 지역이에요
            String holdSql = """
                    UPDATE bike SET held_by = ?
                     WHERE tenant = ? AND bike = ? AND held_by IS NULL""";
            int right = write(db, holdSql, "U1", "A", "B17");
            int again = write(db, holdSql, "U9", "A", "B17");
            //#endregion
            say("승인(지역까지): 바뀐 줄 %d → %s", right, rows(db, "SELECT tenant, held_by FROM bike ORDER BY tenant"));
            say("뒤이어 온 U9의 승인: 바뀐 줄 %d. 지도에는 아직 \"가능\"으로 보였어요", again);
        }
    }
}
