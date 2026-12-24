// 노트: 40-99_Kotlin_JVM과_자바_상호운용_복습
package interop.review;

import java.io.IOException;
import java.util.List;

public class Counter {
    // region counter
    public static String morning(List<String> lines) {
        try {
            Stock stock = Stock.load(lines);
            return "다 떨어짐 " + stock.runningOut() + ", 곧 떨어짐 " + stock.runningOut(3);
        } catch (IOException problem) {
            return problem.getMessage();
        }
    }
    // endregion
}
