import java.util.regex.*;

public class Quiz {
    static final Pattern TIME = Pattern.compile("^\\[(\\d+\\.\\d+)s\\]");
    static final Pattern HEAP = Pattern.compile(" (\\d+)M->(\\d+)M\\(\\d+M\\) ");
    static final Pattern MS = Pattern.compile("(\\d+\\.\\d+)ms$");

    static double num(Pattern p, String s, int g) {
        Matcher m = p.matcher(s);
        m.find();
        return Double.parseDouble(m.group(g));
    }

    public static void main(String[] args) {
        String[] log = {
            "[1.000s][info][gc] GC(7) Pause Young (Normal) (G1 Evacuation Pause) 120M->20M(256M) 3.000ms",
            "[1.500s][info][gc] GC(8) Pause Young (Normal) (G1 Evacuation Pause) 140M->25M(256M) 4.000ms",
            "[2.000s][info][gc] GC(9) Pause Young (Concurrent Start) (G1 Evacuation Pause) 145M->30M(256M) 5.000ms",
        };
        double prevT = 0, prevAfter = 0, pause = 0;
        StringBuilder rates = new StringBuilder();
        for (int i = 0; i < log.length; i++) {
            double t = num(TIME, log[i], 1), before = num(HEAP, log[i], 1), after = num(HEAP, log[i], 2), ms = num(MS, log[i], 1);
            if (i > 0) {
                rates.append((int) ((before - prevAfter) / (t - prevT))).append(" ");
                pause += ms;
            }
            prevT = t;
            prevAfter = after;
        }
        double span = num(TIME, log[log.length - 1], 1) - num(TIME, log[0], 1);
        System.out.println(rates + "MiB/s | " + String.format("%.1f", pause / (span * 1000) * 100) + "% | +" + (int) (num(HEAP, log[2], 2) - num(HEAP, log[0], 2)) + "M");
    }
}
