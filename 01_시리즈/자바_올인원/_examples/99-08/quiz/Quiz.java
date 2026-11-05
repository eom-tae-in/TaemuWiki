import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;

public class Quiz {
    public static void main(String[] args) {
        LocalDate done = LocalDate.of(2028, 2, 26);
        for (int g : new int[]{1, 3, 7, 21}) System.out.print(done.plusDays(g) + (g == 21 ? "\n" : " "));

        LocalDate jan31 = LocalDate.of(2026, 1, 31);
        System.out.println(jan31.plusMonths(1) + " " + jan31.plusMonths(1).plusMonths(1) + " " + jan31.plusMonths(2));

        LocalDate mar1 = LocalDate.of(2026, 3, 1);
        System.out.println(Period.between(jan31, mar1) + " " + ChronoUnit.DAYS.between(jan31, mar1) + " " + ChronoUnit.MONTHS.between(jan31, mar1));

        double ef = 2.5;
        for (int q : new int[]{4, 3}) ef = Math.max(1.3, ef + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)));
        System.out.printf("%.2f %d %d%n", ef, (int) Math.ceil(6 * ef), Math.round(6 * ef));
    }
}
