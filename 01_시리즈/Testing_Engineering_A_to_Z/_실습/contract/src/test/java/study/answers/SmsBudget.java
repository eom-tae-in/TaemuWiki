package study.answers;

import study.http.PatientLookup;
import study.unlock.Result;

import java.util.*;

/** 연습문제 26. 물음 하나가 500ms를 쓰고 200, 400, 800ms를 쉬며 모두 합쳐 2초일 때 언제 묻나요? */
public class SmsBudget {
    public static void main(String[] args) {
        for (int tries : new int[]{10, 3}) {
            long[] now = {0};
            var asked = new ArrayList<Long>();
            var lookup = new PatientLookup(new PatientLookup.Time() {
                public long millis() { return now[0]; }
                public void sleep(long millis) { now[0] += millis; }
            });
            Result r = lookup.ask(left -> { asked.add(now[0]); now[0] += Math.min(500, left.toMillis()); return Result.PENDING; }, tries, 200, 2_000);
            System.out.println("많아야 " + tries + "번: 물은 때 " + asked + ", 그만둔 때 " + now[0] + ", " + r);
        }
    }
}
