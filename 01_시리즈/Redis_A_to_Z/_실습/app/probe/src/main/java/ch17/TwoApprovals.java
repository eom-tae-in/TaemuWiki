package ch17;

import lab.*;

import java.util.Collections;

import static lab.Lab.*;

/** A02. 버전 7을 본 두 요청이 같은 순간에 승인을 눌러요. */
public class TwoApprovals {
    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd17a", 8)) {
            var bikes = new Bikes(db);
            var rows = together(2, () -> bikes.approve("A", "B17", 7));
            Collections.sort(rows);
            say("두 요청이 바꾼 행: %s", rows);
            say("%s", db.rows("SELECT CONCAT(tenant_id,'/',bike_id,' ',version_no,':',bike_state) FROM bike ORDER BY 1"));
            check("[0, 1]", rows.toString(), "한 요청만 바꿔요");
            check("8:HELD", bikes.read("A", "B17").toString(), "A/B17");
            check("7:AVAILABLE", bikes.read("B", "B17").toString(), "B/B17은 그대로");
        }
    }
}
